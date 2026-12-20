package warstuff.item;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.registry.WTriggers;

public class wMedKit extends Item {
    private static final int ABSORPTION_TICKS = 200;

    public enum Treatment {
        BANDAGE(3, 0, 12),
        SMALL(4, 80, 0),
        BIG(8, 160, 32),
        PAINKILLER(0, 0, 0);

        private final int heal;
        private final int regeneration;
        private final int useTicks;

        Treatment(int heal, int regeneration, int useTicks) {
            this.heal = heal;
            this.regeneration = regeneration;
            this.useTicks = useTicks;
        }
    }

    private final Treatment treatment;

    public wMedKit(Properties properties, Treatment treatment) {
        super(properties);
        this.treatment = treatment;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!canUse(player)) {
            return InteractionResultHolder.fail(stack);
        }
        if (this.treatment.useTicks > 0) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            applyTreatment(serverPlayer, stack);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return this.treatment.useTicks;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (this.treatment.useTicks > 0 && entity instanceof ServerPlayer player && canUse(player)) {
            applyTreatment(player, stack);
        }
        return stack;
    }

    private boolean canUse(Player player) {
        if (this.treatment == Treatment.PAINKILLER) {
            return !player.hasEffect(MobEffects.ABSORPTION) && player.getAbsorptionAmount() <= 0.0F;
        }
        return player.getHealth() < player.getMaxHealth()
                || (this.treatment == Treatment.BIG && player.hasEffect(MobEffects.POISON));
    }

    private void applyTreatment(ServerPlayer player, ItemStack stack) {
        if (this.treatment == Treatment.PAINKILLER) {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ABSORPTION_TICKS));
        } else {
            player.heal(this.treatment.heal);
            if (this.treatment.regeneration > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, this.treatment.regeneration));
            }
            if (this.treatment == Treatment.BIG) {
                player.removeEffect(MobEffects.POISON);
            }
        }
        // Сохраняем расход при успешном применении, в том числе в творческом режиме.
        stack.shrink(1);
        String detail = BuiltInRegistries.ITEM.getKey(this).getPath();
        WTriggers.fire(player, "medkit_used", detail);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        if (this.treatment.heal > 0) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.heal", WTooltip.num(this.treatment.heal)));
        }
        if (this.treatment.regeneration > 0) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.regen", WTooltip.num(this.treatment.regeneration / 20.0)));
        }
        if (this.treatment == Treatment.BIG) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.cures_poison"));
        }
        if (this.treatment == Treatment.PAINKILLER) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.absorption", WTooltip.num(4), WTooltip.num(ABSORPTION_TICKS / 20.0)));
        }
        tooltip.add(this.treatment.useTicks > 0
                ? WTooltip.hint("tooltip.warstuff.medical_hold", WTooltip.num(this.treatment.useTicks / 20.0))
                : WTooltip.hint("tooltip.warstuff.use"));
    }
}
