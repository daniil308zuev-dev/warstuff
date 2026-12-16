package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import warstuff.registry.WSounds;

/**
 * Тип лагерной постройки: малая палатка, большая палатка, бункер.
 *
 * <p>Знает свой предмет-ящик для каждого цвета, позицию ящика-маркера в развёрнутой
 * постройке (по нему же идёт сворачивание), скорость разворачивания и звуки.</p>
 */
public enum CampType {
    SMALL_TENT(new String[]{"wfsmalltent", "wdsmalltent", "wssmalltent"}, new BlockPos(1, 0, 1), 5),
    BIG_TENT(new String[]{"wfbigtent", "wdbigtent", "wsbigtent"}, new BlockPos(2, 0, 3), 10),
    BUNKER(new String[]{"wfbunker", "wdbunker", "wsbunker"}, new BlockPos(2, 0, 1), 8);

    private final String[] itemIds;
    private final BlockPos markerOffset;
    private final int blocksPerTick;

    CampType(String[] itemIds, BlockPos markerOffset, int blocksPerTick) {
        this.itemIds = itemIds;
        this.markerOffset = markerOffset;
        this.blocksPerTick = blocksPerTick;
    }

    /** Id предмета-ящика для цвета 0 (лес), 1 (пустыня), 2 (снег). */
    public String itemId(int color) {
        return this.itemIds[Math.floorMod(color, this.itemIds.length)];
    }

    /** Смещение ящика-маркера относительно точки установки (origin). */
    public BlockPos markerOffset() {
        return this.markerOffset;
    }

    /** Сколько блоков ставится за один тик при разворачивании. */
    public int blocksPerTick() {
        return this.blocksPerTick;
    }

    public Holder<SoundEvent> deploySound() {
        return this == BUNKER ? WSounds.BUNKER_DEPLOY : WSounds.TENT_DEPLOY;
    }

    public float deployVolume() {
        return this == BUNKER ? 1.05F : (this == BIG_TENT ? 1.0F : 0.9F);
    }

    public float deployPitch() {
        return this == BIG_TENT ? 0.90F : 1.0F;
    }

    public float foldVolume() {
        return this == BUNKER ? 1.0F : 0.85F;
    }

    public float foldPitch() {
        return this == BUNKER ? 0.85F : 1.0F;
    }
}
