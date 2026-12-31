package warstuff.block;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;

/**
 * Логика резервного генератора подземного комплекса.
 * Хранит установленные предохранители, топливо, границы подэтажа B2 и
 * управляет поэтапным (секционным) включением и отключением систем комплекса.
 */
public final class ComplexGeneratorBlockEntity extends BlockEntity {
    public static final int REQUIRED_FUSES = 2;
    public static final int TOTAL_SECTIONS = 4;
    private static final int[] SECTION_TICKS = {15, 35, 55, 75};

    private int fuses;
    private boolean fueled;
    private boolean running;
    private int cascadeTick;
    private int activeSection;
    private int smokeTimer;
    private BlockPos minBound;
    private BlockPos maxBound;

    public ComplexGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.COMPLEX_GENERATOR.get(), pos, state);
    }

    /** Детерминированный 4-значный PIN сейфа для данного комплекса (slot 0 — оружейная, 1 — командный). */
    public static String pinFor(long complexSeed, int slot) {
        long h = complexSeed ^ (slot == 0 ? 0x517CC1B727220A95L : 0x9E3779B97F4A7C15L);
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        int code = 1000 + Math.floorMod((int) h, 9000);
        return String.format(Locale.ROOT, "%04d", code);
    }

    public void bindRegion(BlockPos a, BlockPos b) {
        this.minBound = new BlockPos(
                Math.min(a.getX(), b.getX()),
                Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ()));
        this.maxBound = new BlockPos(
                Math.max(a.getX(), b.getX()),
                Math.max(a.getY(), b.getY()),
                Math.max(a.getZ(), b.getZ()));
        setChanged();
    }

    private BlockPos effectiveMin() {
        return minBound != null ? minBound : worldPosition.offset(-14, -2, -24);
    }

    private BlockPos effectiveMax() {
        return maxBound != null ? maxBound : worldPosition.offset(14, 5, 14);
    }

    public int fuses() {
        return fuses;
    }

    public boolean fueled() {
        return fueled;
    }

    public boolean running() {
        return running;
    }

    public int activeSection() {
        return activeSection;
    }

    public void interact(ServerPlayer player, ItemStack preferred) {
        if (!(level instanceof ServerLevel server)) return;
        ItemStack fuseStack = findItem(player, preferred, WItems.POWER_FUSE.get());
        if (fuses < REQUIRED_FUSES && !fuseStack.isEmpty()) {
            fuseStack.consume(1, player);
            fuses++;
            syncStage(server);
            server.playSound(null, worldPosition, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.85F, 1.15F);
            player.displayClientMessage(Component.translatable("message.warstuff.generator.fuse_installed", fuses)
                    .withStyle(ChatFormatting.YELLOW), true);
            setChanged();
            return;
        }
        ItemStack fuelStack = findItem(player, preferred, WItems.FUEL_CANISTER.get());
        if (!fueled && !fuelStack.isEmpty()) {
            fuelStack.consume(1, player);
            fueled = true;
            syncStage(server);
            server.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.9F, 0.85F);
            player.displayClientMessage(Component.translatable("message.warstuff.generator.fueled")
                    .withStyle(ChatFormatting.YELLOW), true);
            setChanged();
            return;
        }
        if (fuses < REQUIRED_FUSES || !fueled) {
            Component fuelText = Component.translatable(fueled
                    ? "message.warstuff.generator.fuel_yes" : "message.warstuff.generator.fuel_no");
            player.displayClientMessage(Component.translatable("message.warstuff.generator.needs_parts",
                    fuses, fuelText).withStyle(ChatFormatting.GOLD), true);
            server.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, 0.65F);
            return;
        }
        running = !running;
        cascadeTick = 0;
        syncStage(server);
        if (running) {
            WTriggers.fire(player, "complex_power");
            server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.95F, 0.85F);
            server.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8F, 0.6F);
            player.displayClientMessage(Component.translatable("message.warstuff.generator.starting")
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.9F, 0.8F);
            player.displayClientMessage(Component.translatable("message.warstuff.generator.stopped")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        setChanged();
    }

    private static ItemStack findItem(ServerPlayer player, ItemStack preferred, net.minecraft.world.item.Item target) {
        if (!preferred.isEmpty() && preferred.is(target)) return preferred;
        if (player.getMainHandItem().is(target)) return player.getMainHandItem();
        if (player.getOffhandItem().is(target)) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    private void syncStage(ServerLevel server) {
        int stage;
        if (running) stage = 3;
        else if (fuses >= REQUIRED_FUSES && fueled) stage = 2;
        else if (fuses > 0 || fueled) stage = 1;
        else stage = 0;
        BlockState state = getBlockState();
        if (state.getBlock() instanceof ComplexGeneratorBlock && state.getValue(ComplexGeneratorBlock.STAGE) != stage) {
            server.setBlock(worldPosition, state.setValue(ComplexGeneratorBlock.STAGE, stage), Block.UPDATE_ALL);
        }
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, ComplexGeneratorBlockEntity gen) {
        if (!(level instanceof ServerLevel server)) return;
        if (gen.running) {
            if (gen.activeSection < TOTAL_SECTIONS) {
                gen.cascadeTick++;
                for (int sec = gen.activeSection + 1; sec <= TOTAL_SECTIONS; sec++) {
                    if (gen.cascadeTick >= SECTION_TICKS[sec - 1]) {
                        gen.activeSection = sec;
                        gen.applySection(server, sec, true);
                        gen.setChanged();
                    }
                }
            }
            if (++gen.smokeTimer >= 18) {
                gen.smokeTimer = 0;
                server.sendParticles(ParticleTypes.SMOKE,
                        pos.getX() + 0.72, pos.getY() + 1.05, pos.getZ() + 0.65,
                        2, 0.05, 0.05, 0.05, 0.01);
            }
        } else if (gen.activeSection > 0) {
            gen.cascadeTick++;
            if (gen.cascadeTick >= 8) {
                gen.cascadeTick = 0;
                int shut = gen.activeSection;
                gen.activeSection--;
                gen.applySection(server, shut, false);
                gen.setChanged();
            }
        }
    }

    private void applySection(ServerLevel server, int section, boolean on) {
        BlockPos min = effectiveMin();
        BlockPos max = effectiveMax();
        boolean anyChanged = false;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (!server.isLoaded(p)) continue;
            BlockState st = server.getBlockState(p);
            if (st.getBlock() instanceof ComplexLampBlock
                    && st.getValue(ComplexLampBlock.SECTION) == section
                    && st.getValue(ComplexLampBlock.LIT) != on) {
                server.setBlock(p, st.setValue(ComplexLampBlock.LIT, on), Block.UPDATE_ALL);
                anyChanged = true;
            } else if (section == 3 && st.getBlock() instanceof ServerRackBlock
                    && st.getValue(ServerRackBlock.POWERED) != on) {
                server.setBlock(p, st.setValue(ServerRackBlock.POWERED, on), Block.UPDATE_ALL);
                anyChanged = true;
            } else if (st.getBlock() instanceof ComplexTerminalBlock) {
                int termSec = st.getValue(ComplexTerminalBlock.ROLE) == ComplexTerminalBlock.Role.SERVER ? 3 : 4;
                if (termSec == section && st.getValue(ComplexTerminalBlock.POWERED) != on) {
                    server.setBlock(p, st.setValue(ComplexTerminalBlock.POWERED, on), Block.UPDATE_ALL);
                    anyChanged = true;
                }
            } else if (st.getBlock() instanceof BlastDoorBlock
                    && st.getValue(BlastDoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && st.getValue(BlastDoorBlock.SECTION) == section) {
                BlastDoorBlock.setPowered(server, p.immutable(), on);
                anyChanged = true;
            }
        }
        if (anyChanged) {
            server.playSound(null, worldPosition,
                    on ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.COPPER_BULB_TURN_OFF,
                    SoundSource.BLOCKS, 0.9F, 0.85F + section * 0.1F);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Fuses", fuses);
        tag.putBoolean("Fueled", fueled);
        tag.putBoolean("Running", running);
        tag.putInt("CascadeTick", cascadeTick);
        tag.putInt("ActiveSection", activeSection);
        if (minBound != null && maxBound != null) {
            tag.putLong("MinBound", minBound.asLong());
            tag.putLong("MaxBound", maxBound.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuses = Math.max(0, Math.min(REQUIRED_FUSES, tag.getInt("Fuses")));
        fueled = tag.getBoolean("Fueled");
        running = tag.getBoolean("Running");
        cascadeTick = tag.getInt("CascadeTick");
        activeSection = Math.max(0, Math.min(TOTAL_SECTIONS, tag.getInt("ActiveSection")));
        if (tag.contains("MinBound") && tag.contains("MaxBound")) {
            minBound = BlockPos.of(tag.getLong("MinBound"));
            maxBound = BlockPos.of(tag.getLong("MaxBound"));
        }
    }
}
