package warstuff.block;

/** Палатка 5x7x3: 143 блока, извлечённых из {@code wSmallTent} 1.7.10. */
public final class wSmallTent extends wStructureBlock {
    public wSmallTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.SMALL_TENT_PARTS;
    }
}
