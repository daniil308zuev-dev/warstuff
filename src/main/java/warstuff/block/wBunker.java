package warstuff.block;

/**
 * Бункер 7x7: бронеплиты, камуфляжные стены, бойницы, железная дверь и бруствер из мешков.
 * Служит ящиком-маркером лагеря; саму постройку собирает {@link CampDeployer}.
 */
public final class wBunker extends wStructureBlock {
    public wBunker(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected CampType campType() {
        return CampType.BUNKER;
    }
}
