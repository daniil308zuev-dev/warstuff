package warstuff.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Замаскированный люк бункера (2.4).
 *
 * <p>Это обычная ванильная ловушка-трапдор ({@link TrapDoorBlock}) с камуфляжной моделью.
 * Ставится в слой крыши бункера с {@code half=top}, поэтому закрытый люк лежит заподлицо
 * с землёй (толщина 3 px, верх на уровне земли) и не торчит над поверхностью. Открытый люк
 * над лестницей работает как проход благодаря ванильной логике {@code trapdoorUsableAsLadder}:
 * по лестнице можно спускаться и подниматься прямо через люк. ПКМ открывает/закрывает,
 * красный камень тоже работает. Блок только для построек: без предмета и без дропа.</p>
 */
public class CampHatchBlock extends TrapDoorBlock {
    public static final MapCodec<CampHatchBlock> CODEC = simpleCodec(CampHatchBlock::new);

    public CampHatchBlock(BlockBehaviour.Properties properties) {
        // STONE: открывается рукой (в отличие от IRON), звуки металлической трапдоры.
        super(BlockSetType.STONE, properties);
    }

    @Override
    public MapCodec<? extends TrapDoorBlock> codec() {
        return CODEC;
    }

    /**
     * Открытый люк: для наведения ПКМ считаем клетку полной (чтобы его было легко закрыть
     * сверху, не целясь в торец плиты), а для коллизии - пустой, чтобы свободно проходить
     * и спускаться по лестнице.
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.block() : super.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }
}
