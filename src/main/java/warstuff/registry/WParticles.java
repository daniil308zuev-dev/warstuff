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

    private WParticles() {
    }
}
