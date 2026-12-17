package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.block.wSupplyCrateBlockEntity;

/**
 * Типы блок-сущностей WarStuff. Пока один: {@code warstuff:supply_crate} для военного
 * ящика снабжения (3.1), который выпадает с неба и открывается как сундук.
 */
public final class WBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WarStuff.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<wSupplyCrateBlockEntity>> SUPPLY_CRATE =
            BLOCK_ENTITIES.register("supply_crate", () -> BlockEntityType.Builder
                    .of(wSupplyCrateBlockEntity::new, WBlocks.WSUPPLYCRATE.get())
                    .build(null));

    private WBlockEntities() {
    }
}
