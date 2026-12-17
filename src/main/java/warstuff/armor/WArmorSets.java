package warstuff.armor;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import warstuff.WarStuff;
import warstuff.registry.WEffects;
import warstuff.registry.WItems;

/**
 * Бонусы полных комплектов брони (2.10).
 *
 * <p>Комплект считается надетым, когда на игроке все четыре элемента одного цвета:
 * шлем, бронежилет, штаны и ботинки. Бонусы:</p>
 * <ul>
 *   <li><b>Лесной</b> - +10% скорости и маскировка: мобы замечают игрока на 40% меньшем
 *       расстоянии (множитель видимости 0.6);</li>
 *   <li><b>Пустынный</b> - не загорается (огонь, лава, молотов не поджигают) и +10% скорости
 *       на песке и песчанике;</li>
 *   <li><b>Снежный</b> - не замерзает и +10% скорости на снегу и льду.</li>
 * </ul>
 *
 * <p>Скорость добавляется временным модификатором атрибуты (не сохраняется в NBT и
 * пересчитывается каждый тик), поэтому при снятии или поломке элемента комплекта бонус
 * пропадает сам. Противогаз занимает слот шлема и, как любой другой шлем, ломает комплект -
 * это осознанный выбор между защитой от дыма и бонусом сета.</p>
 */
public final class WArmorSets {
    public enum SetType {
        NONE, FOREST, DESERT, SNOW
    }

    public static final ResourceLocation SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "armor_set_speed");
    /** +10% к базовой скорости. */
    public static final double SPEED_BONUS = 0.10;
    /** Множитель радиуса обнаружения для лесного комплекта: 60% от обычного. */
    public static final double FOREST_VISIBILITY = 0.60;

    private WArmorSets() {
    }

    /** Какой полный комплект надет (или NONE). */
    public static SetType wornBy(Player player) {
        if (isWearing(player, WItems.WF_HELMET.get(), WItems.WF_BODY.get(),
                WItems.WF_LEGS.get(), WItems.WF_BOOTS.get())) {
            return SetType.FOREST;
        }
        if (isWearing(player, WItems.WD_HELMET.get(), WItems.WD_BODY.get(),
                WItems.WD_LEGS.get(), WItems.WD_BOOTS.get())) {
            return SetType.DESERT;
        }
        if (isWearing(player, WItems.WS_HELMET.get(), WItems.WS_BODY.get(),
                WItems.WS_LEGS.get(), WItems.WS_BOOTS.get())) {
            return SetType.SNOW;
        }
        return SetType.NONE;
    }

    private static boolean isWearing(Player player, Item... pieces) {
        EquipmentSlot[] slots = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        for (int i = 0; i < slots.length; i++) {
            if (!player.getItemBySlot(slots[i]).is(pieces[i])) {
                return false;
            }
        }
        return true;
    }

    /**
     * Пересчитывает бонусы игрока: скорость, защиту от огня/мороза. Возвращает true, если
     * надет полный комплект. Вызывается каждый серверный тик и из аудита.
     */
    public static boolean apply(Player player) {
        SetType set = wornBy(player);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean speedActive = set == SetType.FOREST
                || (set == SetType.DESERT && isDesertGround(player))
                || (set == SetType.SNOW && isSnowGround(player));
        if (speed != null) {
            if (speedActive) {
                AttributeModifier current = speed.getModifier(SPEED_MODIFIER_ID);
                if (current == null || Math.abs(current.amount() - SPEED_BONUS) > 1.0E-6) {
                    speed.addOrUpdateTransientModifier(new AttributeModifier(
                            SPEED_MODIFIER_ID, SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            } else if (speed.hasModifier(SPEED_MODIFIER_ID)) {
                speed.removeModifier(SPEED_MODIFIER_ID);
            }
        }

        if (set == SetType.DESERT) {
            if (player.getRemainingFireTicks() > 0) {
                player.setRemainingFireTicks(0);
            }
            if (player.hasEffect(WEffects.BURNING)) {
                player.removeEffect(WEffects.BURNING);
            }
        } else if (set == SetType.SNOW && player.getTicksFrozen() > 0) {
            player.setTicksFrozen(0);
        }
        return set != SetType.NONE;
    }

    /** Лесной комплект уменьшает радиус обнаружения игрока мобами. */
    public static boolean hidesFromMobs(Player player) {
        return wornBy(player) == SetType.FOREST;
    }

    private static boolean isDesertGround(Player player) {
        Block ground = groundBelow(player);
        return ground == Blocks.SAND || ground == Blocks.RED_SAND || ground == Blocks.SANDSTONE
                || ground == Blocks.SMOOTH_SANDSTONE || ground == Blocks.CUT_SANDSTONE
                || ground == Blocks.CHISELED_SANDSTONE || ground == Blocks.SMOOTH_RED_SANDSTONE
                || ground == Blocks.CUT_RED_SANDSTONE || ground == Blocks.CHISELED_RED_SANDSTONE
                || ground == Blocks.SUSPICIOUS_SAND;
    }

    private static boolean isSnowGround(Player player) {
        Block ground = groundBelow(player);
        return ground == Blocks.SNOW || ground == Blocks.SNOW_BLOCK || ground == Blocks.ICE
                || ground == Blocks.PACKED_ICE || ground == Blocks.BLUE_ICE || ground == Blocks.FROSTED_ICE;
    }

    private static Block groundBelow(Player player) {
        return player.level().getBlockState(player.blockPosition().below()).getBlock();
    }
}
