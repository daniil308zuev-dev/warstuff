package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.effect.BurningMobEffect;
import warstuff.effect.SmokedMobEffect;

/** Эффекты мода. */
public final class WEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, WarStuff.MOD_ID);

    /** Горение: огненный урон раз в секунду, держит сущность горящей. */
    public static final DeferredHolder<MobEffect, MobEffect> BURNING =
            EFFECTS.register("burning", BurningMobEffect::new);

    /** В дыму: слегка замедляет и показывает иконку, пока сущность в облаке дымовой гранаты. */
    public static final DeferredHolder<MobEffect, MobEffect> SMOKED =
            EFFECTS.register("smoked", SmokedMobEffect::new);

    private WEffects() {
    }
}
