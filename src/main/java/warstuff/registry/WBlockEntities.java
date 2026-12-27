package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.block.BackpackBlockEntity;
import warstuff.block.wSupplyCrateBlockEntity;

/** Контейнеры WarStuff. */
public final class WBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WarStuff.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<wSupplyCrateBlockEntity>> SUPPLY_CRATE =
            BLOCK_ENTITIES.register("supply_crate", () -> BlockEntityType.Builder
                    .of(wSupplyCrateBlockEntity::new, WBlocks.WSUPPLYCRATE.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BackpackBlockEntity>> BACKPACK =
            BLOCK_ENTITIES.register("backpack", () -> BlockEntityType.Builder.of(BackpackBlockEntity::new,
                    WBlocks.FOREST_PACK.get(), WBlocks.DESERT_PACK.get(), WBlocks.SNOW_PACK.get()).build(null));

    private WBlockEntities() {
    }
}
