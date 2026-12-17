package warstuff.block;

import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WItemTags;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/**
 * Противопехотная мина (2.12).
 *
 * <p>Ставится на землю невзведённой и через {@link #ARM_TICKS} тиков (2 с) взводится -
 * загорается красный светодиод и меняется модель. Взведённая мина взрывается, когда на неё
 * наступает живое существо (кроме наблюдателей), а также когда её задевает чужой взрыв:
 * тогда срабатывает цепная реакция (с ограничением глубины, чтобы плотное минное поле не
 * ушло в бесконечную рекурсию). Обезвреживается ПКМ ножом из тега
 * {@code #warstuff:knives}: мина снимается и возвращается в инвентарь (в креативе - без
 * выдачи предмета).</p>
 */
public class wMineBlock extends Block {
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");
    /** Задержка взвода в тиках. */
    public static final int ARM_TICKS = 40;
    /** Радиус взрыва мины в блоках. */
    public static final float BLAST_RADIUS = 3.5F;
    /** Предохранитель от бесконечной цепной реакции. */
    private static final int MAX_CHAIN = 64;
    private static final ThreadLocal<Integer> CHAIN_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final VoxelShape SHAPE = Shapes.box(1.0 / 16.0, 0.0, 1.0 / 16.0, 15.0 / 16.0, 4.0 / 16.0, 15.0 / 16.0);

    public wMineBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ARMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ARMED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        // Взводим только при появлении блока (не при смене armed=false -> true).
        if (!oldState.is(this) && !level.isClientSide) {
            level.scheduleTick(pos, this, ARM_TICKS);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.is(this) || state.getValue(ARMED)) {
            return;
        }
        level.setBlock(pos, state.setValue(ARMED, true), Block.UPDATE_CLIENTS);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, 0.8F);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel serverLevel) || !state.getValue(ARMED)) {
            return;
        }
        if (!(entity instanceof LivingEntity living) || living.isSpectator()) {
            return;
        }
        trigger(serverLevel, pos, state, living);
    }

    /**
     * Подрыв мины от наступившего существа (или принудительно из аудита). Событие
     * достижения "mine_triggered" шлётся игроку до взрыва, чтобы он успел получить его,
     * даже если погибнет.
     */
    public void trigger(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity triggerer) {
        if (!state.is(this) || !state.getValue(ARMED)) {
            return;
        }
        if (triggerer instanceof ServerPlayer player) {
            WTriggers.fire(player, "mine_triggered");
        }
        detonate(level, pos);
    }

    /** Чужой взрыв подрывает взведённую мину: цепная реакция. */
    @Override
    protected void onExplosionHit(BlockState state, Level level, BlockPos pos, Explosion explosion,
            BiConsumer<ItemStack, BlockPos> dropConsumer) {
        if (level instanceof ServerLevel serverLevel && state.is(this) && state.getValue(ARMED)) {
            detonate(serverLevel, pos);
            return;
        }
        super.onExplosionHit(state, level, pos, explosion, dropConsumer);
    }

    /** Убирает мину и взрывает её; защищено от слишком глубокой цепной реакции. */
    private void detonate(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this)) {
            level.removeBlock(pos, false);
        }
        int depth = CHAIN_DEPTH.get();
        if (depth >= MAX_CHAIN) {
            return;
        }
        CHAIN_DEPTH.set(depth + 1);
        try {
            level.explode(null, null, null,
                    pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                    BLAST_RADIUS, false, Level.ExplosionInteraction.TNT,
                    ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER,
                    WSounds.EXPLOSION_GRENADE);
        } finally {
            CHAIN_DEPTH.set(depth);
        }
    }

    /** ПКМ ножом: обезвредить мину и забрать её (в креативе предмет не выдаётся). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(WItemTags.KNIVES)) {
            if (level instanceof ServerLevel serverLevel) {
                defuse(serverLevel, pos, player);
            }
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Снимает мину с земли, возвращает предмет и шлёт событие достижения "mine_defused". */
    public void defuse(ServerLevel level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return;
        }
        level.removeBlock(pos, false);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, 1.4F);
        if (!player.isCreative()) {
            ItemStack drop = new ItemStack(WItems.WMINE.get());
            if (!player.getInventory().add(drop)) {
                player.drop(drop, false);
            }
        }
        if (player instanceof ServerPlayer serverPlayer) {
            WTriggers.fire(serverPlayer, "mine_defused");
        }
    }

    /** При разрушении блоком игрок забирает мину (взведённую или нет). */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(WItems.WMINE.get()));
    }
}
