package warstuff.block;

/** Большая палатка: 477 блоков, извлечённых из {@code wBigTent} 1.7.10. */
public final class wBigTent extends wStructureBlock {
    public wBigTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.BIG_TENT_PARTS;
    }
}
