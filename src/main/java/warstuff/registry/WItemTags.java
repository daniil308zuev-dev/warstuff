package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import warstuff.WarStuff;

/**
 * Теги предметов WarStuff, на которые опирается код (файлы тегов лежат в
 * {@code data/warstuff/tags/item/}): ножи для обезвреживания мин и метания, броня.
 */
public final class WItemTags {
    public static final TagKey<Item> KNIVES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "knives"));
    public static final TagKey<Item> ARMOR =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "armor"));

    private WItemTags() {
    }
}
