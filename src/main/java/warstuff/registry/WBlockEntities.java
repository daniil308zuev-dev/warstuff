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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<warstuff.block.ConvoyCacheEntity>> CONVOY_CACHE =
            BLOCK_ENTITIES.register("convoy_cache", () -> BlockEntityType.Builder.of(
                    warstuff.block.ConvoyCacheEntity::new, WBlocks.CONVOY_CACHE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<warstuff.block.ComplexGeneratorBlockEntity>> COMPLEX_GENERATOR =
            BLOCK_ENTITIES.register("complex_generator", () -> BlockEntityType.Builder.of(
                    warstuff.block.ComplexGeneratorBlockEntity::new, WBlocks.COMPLEX_GENERATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<warstuff.block.ComplexTerminalBlockEntity>> COMPLEX_TERMINAL =
            BLOCK_ENTITIES.register("complex_terminal", () -> BlockEntityType.Builder.of(
                    warstuff.block.ComplexTerminalBlockEntity::new, WBlocks.COMPLEX_TERMINAL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<warstuff.block.ComplexSafeBlockEntity>> COMPLEX_SAFE =
            BLOCK_ENTITIES.register("complex_safe", () -> BlockEntityType.Builder.of(
                    warstuff.block.ComplexSafeBlockEntity::new, WBlocks.COMPLEX_SAFE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<warstuff.block.HazardBarrelBlockEntity>> HAZARD_BARREL =
            BLOCK_ENTITIES.register("hazard_barrel", () -> BlockEntityType.Builder.of(
                    warstuff.block.HazardBarrelBlockEntity::new, WBlocks.HAZARD_BARREL.get()).build(null));

    private WBlockEntities() {
    }
}
