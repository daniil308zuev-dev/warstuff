package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WBlocks;

/** Поддерживает направленный луч переносного прожектора через самоочищающиеся узлы света. */
public final class FieldFloodlightBlockEntity extends BlockEntity {
    public static final int BEAM_RANGE = 14;

    public FieldFloodlightBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.FIELD_FLOODLIGHT.get(), pos, state);
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, FieldFloodlightBlockEntity floodlight) {
        if (!(level instanceof ServerLevel server) || !state.getValue(FieldFloodlightBlock.LIT)) {
            return;
        }
        if (Math.floorMod(server.getGameTime() + pos.asLong(), 6L) != 0L) {
            return;
        }
        projectBeam(server, pos, state);
    }

    /** Расставляет до 4 узлов направленного света вдоль оси прожектора до первой стены. */
    public static void projectBeam(ServerLevel server, BlockPos origin, BlockState state) {
        if (!state.getValue(FieldFloodlightBlock.LIT)) return;
        Direction dir = state.getValue(FieldFloodlightBlock.FACING);
        BlockPos lastAir = null;
        for (int step = 1; step <= BEAM_RANGE; step++) {
            BlockPos p = origin.relative(dir, step);
            if (!server.isLoaded(p)) break;
            BlockState st = server.getBlockState(p);
            boolean isLight = st.is(WBlocks.FLASHLIGHT_LIGHT.get());
            if (!st.isAir() && !isLight) {
                if (st.canOcclude()) break;
                continue;
            }
            lastAir = p;
            if (step == 3 || step == 7 || step == 11 || step == 14) {
                placeNode(server, p, st, step >= 12 ? 12 : 14);
            }
        }
        if (lastAir != null && !lastAir.equals(origin)) {
            placeNode(server, lastAir, server.getBlockState(lastAir), 13);
        }
    }

    private static void placeNode(ServerLevel server, BlockPos pos, BlockState current, int emission) {
        boolean cave = current.is(Blocks.CAVE_AIR)
                || (current.is(WBlocks.FLASHLIGHT_LIGHT.get()) && current.getValue(FlashlightLightBlock.CAVE));
        BlockState light = WBlocks.FLASHLIGHT_LIGHT.get().defaultBlockState()
                .setValue(FlashlightLightBlock.CAVE, cave)
                .setValue(FlashlightLightBlock.EMISSION, emission);
        if (!current.equals(light)) {
            server.setBlock(pos, light, Block.UPDATE_CLIENTS);
        }
        server.scheduleTick(pos, WBlocks.FLASHLIGHT_LIGHT.get(), 12);
    }
}
