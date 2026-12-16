package warstuff.block;

/**
 * Большая палатка 8x11 (внутри 6x9, стены 3 блока, скат из четырёх блоков на сторону).
 * Служит ящиком-маркером лагеря; саму постройку собирает {@link CampDeployer}.
 */
public final class wBigTent extends wStructureBlock {
    public wBigTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected CampType campType() {
        return CampType.BIG_TENT;
    }
}
