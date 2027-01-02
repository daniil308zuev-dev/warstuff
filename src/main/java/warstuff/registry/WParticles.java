package warstuff.registry;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;

/** Частицы мода. Осколок гранаты - видимый металлический кусочек со скоростью и гравитацией. */
public final class WParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, WarStuff.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHRAPNEL =
            PARTICLES.register("shrapnel", () -> new SimpleParticleType(false));

    /** Свой дым дымовой гранаты: крупный растущий клуб. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SMOKE =
            PARTICLES.register("smoke", () -> new SimpleParticleType(false));

    /** Световое кольцо флешбанга: расширяется от центра вспышки и гаснет. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLASH_RING =
            PARTICLES.register("flash_ring", () -> new SimpleParticleType(false));

    /** Звезда вспышки флешбанга: яркий блик в центре подрыва. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLASH_STAR =
            PARTICLES.register("flash_star", () -> new SimpleParticleType(false));

    /** Токсичный газ повреждённых бочек (4.1.0): жёлто-зелёные клубы у пола лаборатории. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TOXIC_GAS =
            PARTICLES.register("toxic_gas", () -> new SimpleParticleType(false));

    private WParticles() {
    }
}
