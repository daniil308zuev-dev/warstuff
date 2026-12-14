package warstuff.block;

/** Бункер: 319 блоков, извлечённых из {@code wBunker} 1.7.10. */
public final class wBunker extends wStructureBlock {
    public wBunker(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.BUNKER_PARTS;
    }
}
