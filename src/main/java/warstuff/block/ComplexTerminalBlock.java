package warstuff.block;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.network.ComplexTerminalPayload;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;
import warstuff.worldgen.BunkerLocator;
import warstuff.worldgen.ReconSites;

/** Терминал серверной и командного центра подземного комплекса (4.0.0). */
public final class ComplexTerminalBlock extends BaseEntityBlock {
    public static final MapCodec<ComplexTerminalBlock> CODEC = simpleCodec(ComplexTerminalBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final EnumProperty<Role> ROLE = EnumProperty.create("role", Role.class);
    private static final VoxelShape SHAPE = Block.box(0.5, 0, 1.5, 15.5, 16, 14.5);

    public enum Role implements StringRepresentable {
        SERVER("server"),
        COMMAND("command");

        private final String name;

        Role(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public ComplexTerminalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false)
                .setValue(ROLE, Role.SERVER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, ROLE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ComplexTerminalBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (sp.isSpectator()) return InteractionResult.PASS;
        if (!state.getValue(POWERED)) {
            sp.playNotifySound(WSounds.RADIO_STATIC.get(), SoundSource.BLOCKS, 0.45F, 0.85F);
            sp.displayClientMessage(Component.translatable("message.warstuff.terminal.unpowered")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        Role role = state.getValue(ROLE);
        String code = "0451";
        if (server.getBlockEntity(pos) instanceof ComplexTerminalBlockEntity be) {
            code = be.safeCode();
        }
        WTriggers.fire(sp, "complex_terminal", role.getSerializedName());
        boolean intelSynced = false;
        if (role == Role.COMMAND) {
            var map = ReconNotes.find(sp);
            if (!map.isEmpty()) {
                if (ReconIntel.received(map, pos)) {
                    intelSynced = true;
                } else {
                    var lead = ReconSites.intercept(sp, map, pos);
                    if (lead != null) {
                        intelSynced = true;
                        var label = Component.translatable("gui.warstuff.map." + lead.kind().name().toLowerCase(Locale.ROOT));
                        var center = new BlockPos(lead.x(), pos.getY(), lead.z());
                        double distance = Math.hypot(center.getX() - pos.getX(), center.getZ() - pos.getZ());
                        if (distance < 50) {
                            sp.displayClientMessage(Component.translatable("message.warstuff.terminal.intel_nearby", label)
                                    .withStyle(ChatFormatting.GREEN), true);
                        } else {
                            var dir = Component.translatable("command.warstuff.bunker.dir." + BunkerLocator.directionKey(pos, center));
                            sp.displayClientMessage(Component.translatable("message.warstuff.terminal.intel_added",
                                    label, dir, 50 * Math.round(distance / 50)).withStyle(ChatFormatting.GREEN), true);
                        }
                    }
                }
            }
        }
        sp.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.55F, 1.35F);
        PacketDistributor.sendToPlayer(sp, new ComplexTerminalPayload(role == Role.COMMAND, code, intelSynced));
        return InteractionResult.CONSUME;
    }
}
