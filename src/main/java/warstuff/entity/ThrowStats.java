package warstuff.entity;

/**
 * Характеристики метательного заряда: радиус взрыва, фитиль и осколки.
 *
 * <p>Единый источник правды: из этого рекорда берут значения и механика снаряда
 * ({@code wFuseProjectile}, {@code EntityGrenade}), и строки тултипа ({@code wThrowable}),
 * поэтому цифры в подсказке не могут разойтись с поведением.</p>
 *
 * @param blastRadius радиус взрыва (0 - взрыва нет, как у дымовой гранаты)
 * @param fuseTicks   время фитиля в тиках (20 тиков = 1 с)
 * @param fragmentDamage максимальный урон осколками (0 - осколков нет)
 * @param fragmentRadius радиус поражения осколками
 */
public record ThrowStats(float blastRadius, int fuseTicks, float fragmentDamage, double fragmentRadius) {
    /** Есть ли взрыв (у дымовой гранаты его нет). */
    public boolean hasBlast() {
        return this.blastRadius > 0.0F;
    }

    /** Есть ли осколки (у бомбы, динамита и дымовой - нет). */
    public boolean hasFragments() {
        return this.fragmentDamage > 0.0F && this.fragmentRadius > 0.0;
    }
}
