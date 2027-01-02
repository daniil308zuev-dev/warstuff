package warstuff.registry;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import warstuff.WarStuff;

/**
 * Материалы брони и ножей из 1.7.10.
 *
 * <p>В 1.7.10 все три сета брони делили один {@code EnumHelper.addArmorMaterial("WsArmor", 10, {2,4,3,2}, 15)},
 * а текстура выбиралась классом предмета. В 1.21.1 текстура задаётся материалом
 * ({@link ArmorMaterial.Layer}), поэтому материала три — по одному на сет, с идентичными
 * характеристиками. Так текстуры остаются теми же файлами.</p>
 */
public final class WMaterials {
    /** Прочность: EnumHelper.addArmorMaterial("WsArmor", 10, ...) — множитель 10. */
    public static final int ARMOR_DURABILITY_MULTIPLIER = 10;
    /** Enchantability 15 из 1.7.10. */
    private static final int ARMOR_ENCHANTMENT_VALUE = 15;

    public static DeferredHolder<ArmorMaterial, ArmorMaterial> FOREST_ARMOR;
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> DESERT_ARMOR;
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> SNOW_ARMOR;
    /** Противогаз (2.11): отдельный шлем, не входит в комплекты брони. */
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> GAS_MASK;
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> NIGHT_VISION;
    /** Костюм химзащиты (4.1.0): лёгкая защита + полный иммунитет к газу в связке с противогазом. */
    public static DeferredHolder<ArmorMaterial, ArmorMaterial> HAZMAT_ARMOR;

    /**
     * Ножи: прочность, скорость добычи, прибавка к урону, зачаровываемость. Нож бьёт чаще меча,
     * но слабее: 4 / 5 / 6 урона за удар при скорости {@link #KNIFE_ATTACK_SPEED}.
     */
    public static final Tier COMBAT_KNIFE = new KnifeTier(512, 8.0F, 1.0F, 12);
    public static final Tier TACTICAL_KNIFE = new KnifeTier(1024, 9.0F, 2.0F, 12);
    public static final Tier ARMY_KNIFE = new KnifeTier(2048, 10.0F, 3.0F, 12);
    /** Ударов в секунду. У меча 1.6, у кулака 4. */
    public static final double KNIFE_ATTACK_SPEED = 2.0;

    private WMaterials() {
    }

    public static void init() {
        // Форма чинится своей тканью, снаряжение с металлом и стеклом - своими материалами.
        FOREST_ARMOR = register("wfarmor", "wfarmor", () -> Ingredient.of(WItems.F_CAMO_CLOTH.get()));
        DESERT_ARMOR = register("wdarmor", "wdarmor", () -> Ingredient.of(WItems.D_CAMO_CLOTH.get()));
        SNOW_ARMOR = register("wsarmor", "wsarmor", () -> Ingredient.of(WItems.S_CAMO_CLOTH.get()));
        GAS_MASK = register("wgasmask", "wgasmask", () -> Ingredient.of(Items.LEATHER));
        NIGHT_VISION = WarStuff.ARMOR_MATERIALS.register("wnvg", () -> new ArmorMaterial(
                Map.of(ArmorItem.Type.HELMET, 0), 0, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.COPPER_INGOT),
                List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wnvg"))),
                0F, 0F));
        HAZMAT_ARMOR = WarStuff.ARMOR_MATERIALS.register("whazmat", () -> new ArmorMaterial(
                Map.of(
                        ArmorItem.Type.HELMET, 1,
                        ArmorItem.Type.CHESTPLATE, 3,
                        ArmorItem.Type.LEGGINGS, 2,
                        ArmorItem.Type.BOOTS, 1),
                ARMOR_ENCHANTMENT_VALUE,
                SoundEvents.ARMOR_EQUIP_LEATHER,
                () -> Ingredient.of(Items.SLIME_BALL),
                List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "whazmat"))),
                0.0F,
                0.0F));
    }

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(String id, String layerTexture,
            Supplier<Ingredient> repair) {
        return WarStuff.ARMOR_MATERIALS.register(id, () -> new ArmorMaterial(
                Map.of(
                        ArmorItem.Type.HELMET, 2,
                        ArmorItem.Type.CHESTPLATE, 4,
                        ArmorItem.Type.LEGGINGS, 3,
                        ArmorItem.Type.BOOTS, 2),
                ARMOR_ENCHANTMENT_VALUE,
                SoundEvents.ARMOR_EQUIP_GENERIC,
                repair,
                List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, layerTexture))),
                0.0F,
                0.0F));
    }

    /** ToolMaterial 1.7.10: harvestLevel 3 (как алмаз), прочность, скорость, урон, зачаровываемость. */
    private record KnifeTier(int uses, float speed, float attackDamageBonus, int enchantmentValue) implements Tier {
        @Override
        public int getUses() {
            return this.uses;
        }

        @Override
        public float getSpeed() {
            return this.speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return this.attackDamageBonus;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return this.enchantmentValue;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.IRON_INGOT);
        }
    }

    static Holder<ArmorMaterial> forestArmor() {
        return FOREST_ARMOR;
    }
}
