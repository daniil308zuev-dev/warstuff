package warstuff.block;

import java.util.Locale;
import javax.annotation.Nullable;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import warstuff.WConfig;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;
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
    private int fuelTicks;
    private int alarmTicks;
    private int nextWave;
    private BlockPos alarmPos;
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

    /** Остаток топлива в тиках. При fuel_minutes = 0 не расходуется. */
    public int fuelTicks() {
        return fuelTicks;
    }

    public boolean alarmed() {
        return alarmTicks > 0;
    }

    public AABB area() {
        return new AABB(Vec3.atLowerCornerOf(effectiveMin()), Vec3.atLowerCornerOf(effectiveMax()).add(1, 1, 1));
    }

    private int minutesLeft() {
        return Math.max(1, Math.round(fuelTicks / 1200F));
    }

    /** Генератор, в чьих границах лежит этот блок, или null. */
    @Nullable
    public static ComplexGeneratorBlockEntity covering(ServerLevel server, BlockPos pos) {
        for (int cx = (pos.getX() >> 4) - 2; cx <= (pos.getX() >> 4) + 2; cx++) {
            for (int cz = (pos.getZ() >> 4) - 2; cz <= (pos.getZ() >> 4) + 2; cz++) {
                if (!server.hasChunk(cx, cz)) continue;
                for (BlockEntity entity : server.getChunk(cx, cz).getBlockEntities().values()) {
                    if (entity instanceof ComplexGeneratorBlockEntity gen && gen.area().contains(Vec3.atCenterOf(pos))) {
                        return gen;
                    }
                }
            }
        }
        return null;
    }

    /** Неверный код сейфа. Повторная ошибка продлевает тревогу, но не выпускает новую волну сразу. */
    public void raiseAlarm(BlockPos source) {
        int length = WConfig.alarmTicks();
        if (!(level instanceof ServerLevel server) || length <= 0) return;
        boolean fresh = alarmTicks <= 0;
        alarmTicks = length;
        alarmPos = source.immutable();
        if (fresh) {
            setAlarmLamps(server, true);
            ComplexThreat.wave(server, area(), alarmPos, 3, true);
        }
        tell(server, Component.translatable("message.warstuff.complex.alarm").withStyle(ChatFormatting.RED));
        setChanged();
    }

    private void tell(ServerLevel server, Component text) {
        for (Player player : ComplexThreat.players(server, area())) {
            player.displayClientMessage(text, true);
        }
    }

    private void setAlarmLamps(ServerLevel server, boolean on) {
        for (BlockPos p : BlockPos.betweenClosed(effectiveMin(), effectiveMax())) {
            if (!server.isLoaded(p)) continue;
            BlockState st = server.getBlockState(p);
            if (st.getBlock() instanceof ComplexLampBlock && st.getValue(ComplexLampBlock.ALARM) != on) {
                server.setBlock(p, st.setValue(ComplexLampBlock.ALARM, on), Block.UPDATE_ALL);
            }
        }
    }

    private void tickAlarm(ServerLevel server) {
        if (alarmTicks <= 0) return;
        BlockPos source = alarmPos != null ? alarmPos : worldPosition;
        int passed = WConfig.alarmTicks() - alarmTicks;
        if (passed % 40 == 0) {
            server.playSound(null, source, WSounds.ALARM_SIREN.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
        }
        if (alarmTicks % 20 == 0) ComplexThreat.lure(server, area(), source, 1.15);
        if (alarmTicks == WConfig.alarmTicks() / 2) ComplexThreat.wave(server, area(), source, 3, true);
        if (--alarmTicks == 0) {
            setAlarmLamps(server, false);
            tell(server, Component.translatable("message.warstuff.complex.alarm_over").withStyle(ChatFormatting.GRAY));
            setChanged();
        }
    }

    private void tickNoise(ServerLevel server) {
        if (server.getGameTime() % 40 == 0) ComplexThreat.lure(server, area(), worldPosition, 1.0);
        if (--nextWave > 0) return;
        // Первая волна приходит не сразу: игрок успевает дойти до открывшихся дверей.
        ComplexThreat.wave(server, area(), worldPosition, 2, false);
        nextWave = 900 + server.random.nextInt(600);
    }

    private void burnFuel(ServerLevel server) {
        if (WConfig.fuelTicks() <= 0) return;
        fuelTicks--;
        if (fuelTicks == 1200) {
            tell(server, Component.translatable("message.warstuff.generator.low_fuel").withStyle(ChatFormatting.GOLD));
            server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
        }
        if (fuelTicks % 100 == 0) setChanged();
        if (fuelTicks > 0) return;
        fuelTicks = 0;
        fueled = false;
        running = false;
        cascadeTick = 0;
        syncStage(server);
        server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        tell(server, Component.translatable("message.warstuff.generator.out_of_fuel").withStyle(ChatFormatting.RED));
        setChanged();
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
        int canister = WConfig.fuelTicks();
        boolean room = !fueled || canister > 0 && fuelTicks <= canister / 2;
        if (room && !fuelStack.isEmpty()) {
            fuelStack.consume(1, player);
            fuelTicks = (fueled ? fuelTicks : 0) + canister;
            fueled = true;
            syncStage(server);
            server.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.9F, 0.85F);
            player.displayClientMessage(Component.translatable("message.warstuff.generator.fueled")
                    .withStyle(ChatFormatting.YELLOW), true);
            setChanged();
            return;
        }
        if (!preferred.isEmpty() && preferred.is(WItems.FUEL_CANISTER.get())) {
            player.displayClientMessage(canister > 0
                    ? Component.translatable("message.warstuff.generator.tank_full", minutesLeft())
                    : Component.translatable("message.warstuff.generator.tank_endless"), true);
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
            nextWave = 600 + server.random.nextInt(300);
            player.displayClientMessage((canister > 0
                    ? Component.translatable("message.warstuff.generator.starting_fuel", minutesLeft())
                    : Component.translatable("message.warstuff.generator.starting"))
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
        gen.tickAlarm(server);
        if (gen.running) {
            gen.tickNoise(server);
            gen.burnFuel(server);
        }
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
        tag.putInt("FuelTicks", fuelTicks);
        tag.putInt("NextWave", nextWave);
        tag.putInt("AlarmTicks", alarmTicks);
        if (alarmPos != null) tag.putLong("AlarmPos", alarmPos.asLong());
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
        // До 4.3.0 топливо не тратилось. Заправленный тогда бак считаем полным.
        fuelTicks = tag.contains("FuelTicks") ? Math.max(0, tag.getInt("FuelTicks")) : fueled ? WConfig.fuelTicks() : 0;
        nextWave = tag.contains("NextWave") ? tag.getInt("NextWave") : 900;
        alarmTicks = Math.max(0, Math.min(WConfig.alarmTicks(), tag.getInt("AlarmTicks")));
        alarmPos = tag.contains("AlarmPos") ? BlockPos.of(tag.getLong("AlarmPos")) : null;
        if (tag.contains("MinBound") && tag.contains("MaxBound")) {
            minBound = BlockPos.of(tag.getLong("MinBound"));
            maxBound = BlockPos.of(tag.getLong("MaxBound"));
        }
    }
}
