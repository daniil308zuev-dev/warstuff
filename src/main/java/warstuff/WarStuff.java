package warstuff;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ArmorMaterial;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import warstuff.registry.WBlocks;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WCreativeTab;
import warstuff.registry.WEffects;
import warstuff.registry.WEntities;
import warstuff.registry.WFeatures;
import warstuff.registry.WItems;
import warstuff.registry.WMaterials;
import warstuff.registry.WParticles;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/**
 * WarStuff: палатки, бункеры, камуфляж и снаряжение.
 *
 * <p>Порт 1:1 с Forge 1.7.10. Исходники утрачены, эталон восстановлен декомпиляцией
 * оригинального jar и лежит в {@code .legacy/}: читаемый код — {@code .legacy/resolved},
 * инвентарь регистраций — {@code .legacy/registry.csv}.</p>
 */
@Mod(WarStuff.MOD_ID)
public final class WarStuff {
    public static final String MOD_ID = "warstuff";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public WarStuff(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        ARMOR_MATERIALS.register(modBus);
        CREATIVE_TABS.register(modBus);
        WParticles.PARTICLES.register(modBus);
        WEffects.EFFECTS.register(modBus);
        WSounds.SOUNDS.register(modBus);
        WFeatures.FEATURES.register(modBus);
        WTriggers.TRIGGERS.register(modBus);
        WBlockEntities.BLOCK_ENTITIES.register(modBus);

        WConfig.register(modBus, container);

        // Порядок важен: предметы ссылаются на блоки, вкладка — на предметы.
        WMaterials.init();
        WBlocks.init();
        WItems.init();
        WEntities.init();
        WCreativeTab.init();

        LOGGER.info("WarStuff: зарегистрировано {} блоков и {} предметов",
                WBlocks.ALL.size(), WItems.ALL.size());
    }
}
