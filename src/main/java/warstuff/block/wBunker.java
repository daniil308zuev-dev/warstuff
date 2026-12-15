package warstuff.block;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import warstuff.registry.WSounds;

/** Бункер: 319 блоков, извлечённых из {@code wBunker} 1.7.10. */
public final class wBunker extends wStructureBlock {
    public wBunker(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.BUNKER_PARTS;
    }

    /** Бункер звучит тяжелее палатки: глухой удар, укладка блоков, скрип. */
    @Override
    protected Holder<SoundEvent> deploySound() {
        return WSounds.BUNKER_DEPLOY;
    }

    @Override
    protected float deployVolume() {
        return 1.05F;
    }
}
