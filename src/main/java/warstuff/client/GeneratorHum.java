package warstuff.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import warstuff.block.ComplexGeneratorBlock;
import warstuff.registry.WSounds;

/** Гул работающего генератора. Один звук на генератор, плавно нарастает и затухает. */
public final class GeneratorHum extends AbstractTickableSoundInstance {
    private static final float LOUDNESS = 0.9F;
    private static final Map<BlockPos, GeneratorHum> PLAYING = new HashMap<>();

    private final BlockPos pos;
    private final Level level;

    private GeneratorHum(BlockPos pos, Level level) {
        super(WSounds.GENERATOR_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.pos = pos;
        this.level = level;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.05F;
        this.pitch = 0.7F;
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
    }

    /** Вызывается каждый тик работающим генератором. */
    public static void keep(BlockPos pos) {
        Minecraft client = Minecraft.getInstance();
        GeneratorHum playing = PLAYING.get(pos);
        if (client.level == null || playing != null && !playing.isStopped() && playing.level == client.level
                && client.getSoundManager().isActive(playing)) {
            return;
        }
        // За пределами слышимости игра сама снимает звук, поэтому далеко его не запускаем.
        if (client.player == null || client.player.distanceToSqr(pos.getCenter()) > 20 * 20) return;
        PLAYING.values().removeIf(hum -> hum.isStopped() || hum.level != client.level);
        GeneratorHum hum = new GeneratorHum(pos.immutable(), client.level);
        PLAYING.put(hum.pos, hum);
        client.getSoundManager().play(hum);
    }

    @Override
    public void tick() {
        var state = this.level.getBlockState(this.pos);
        boolean on = state.getBlock() instanceof ComplexGeneratorBlock && state.getValue(ComplexGeneratorBlock.STAGE) == 3;
        if (Minecraft.getInstance().level != this.level || !on && this.volume < 0.06F) {
            stop();
            return;
        }
        this.volume = Math.clamp(this.volume + (on ? 0.03F : -0.03F), 0.05F, LOUDNESS);
        this.pitch = Math.clamp(this.pitch + (on ? 0.01F : -0.015F), 0.5F, 1.0F);
    }
}
