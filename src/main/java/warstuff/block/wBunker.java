package warstuff.block;

/**
 * Бункер 9x9 (комната 7x7x4 под маскировкой): заглублённая постройка с камуфляжной крышей
 * вровень с землёй, замаскированным люком в центре и заросшим бугром маскировки вокруг.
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
