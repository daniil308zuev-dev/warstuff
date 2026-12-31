package warstuff.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player ally) || ally == player || !ally.isAlive() || !canUse(ally)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer medic) {
            treatAlly(medic, ally, stack);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** Применение аптечки, бинта или обезболивающего к раненому товарищу (4.3.0). */
    public boolean treatAlly(ServerPlayer medic, Player ally, ItemStack stack) {
        if (!ally.isAlive() || !canUse(ally) || stack.isEmpty()) {
            return false;
        }
        applyEffects(ally);
        stack.shrink(1);
        if (medic.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.4, ally.getZ(),
                    5, 0.35, 0.3, 0.35, 0.02);
            sl.playSound(null, ally.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 0.65F, 1.25F);
        }
        Component itemName = getDescription();
        medic.displayClientMessage(Component.translatable("message.warstuff.medkit.treated_ally",
                ally.getDisplayName(), itemName).withStyle(ChatFormatting.GREEN), true);
        ally.displayClientMessage(Component.translatable("message.warstuff.medkit.treated_by",
                medic.getDisplayName(), itemName).withStyle(ChatFormatting.GREEN), true);
        String detail = BuiltInRegistries.ITEM.getKey(this).getPath();
        WTriggers.fire(medic, "medkit_used", detail);
        WTriggers.fire(medic, "coop_medic");
        return true;
    }

    private boolean canUse(Player player) {
        if (this.treatment == Treatment.PAINKILLER) {
            return !player.hasEffect(MobEffects.ABSORPTION) && player.getAbsorptionAmount() <= 0.0F;
        }
        return player.getHealth() < player.getMaxHealth()
                || (this.treatment == Treatment.BIG && player.hasEffect(MobEffects.POISON));
    }

    private void applyEffects(Player target) {
        if (this.treatment == Treatment.PAINKILLER) {
            target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ABSORPTION_TICKS));
        } else {
            target.heal(this.treatment.heal);
            if (this.treatment.regeneration > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, this.treatment.regeneration));
            }
            if (this.treatment == Treatment.BIG) {
                target.removeEffect(MobEffects.POISON);
            }
        }
    }

    private void applyTreatment(ServerPlayer player, ItemStack stack) {
        applyEffects(player);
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
        tooltip.add(WTooltip.hint("tooltip.warstuff.medkit_ally"));
    }
}
