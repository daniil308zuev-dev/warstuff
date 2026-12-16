package warstuff.block;

/**
 * Малая палатка 6x7 (внутри 4x5, стены 2 блока, скат из трёх блоков на сторону).
 * Служит ящиком-маркером лагеря; саму постройку собирает {@link CampDeployer}.
 */
public final class wSmallTent extends wStructureBlock {
    public wSmallTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected CampType campType() {
        return CampType.SMALL_TENT;
    }
}
