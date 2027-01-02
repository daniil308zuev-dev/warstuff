package warstuff.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
import warstuff.registry.WEffects;
import warstuff.registry.WTriggers;

/**
 * Автоинжектор-антидот (4.1.0): мгновенно снимает токсичный газ, отравление,
 * иссушение и тошноту, а также даёт 20 секунд химического иммунитета.
 */
public final class AntidoteItem extends Item {
    public static final String TOOLTIP_KEY = "tooltip.warstuff.antidote";
    public static final int IMMUNITY_TICKS = 400;
    private static final String IMMUNITY_TAG = "warstuff_antidote_until";

    public AntidoteItem(Properties properties) {
        super(properties.stacksTo(4));
    }

    public static boolean isImmune(LivingEntity entity) {
        return entity.getPersistentData().getLong(IMMUNITY_TAG) > entity.level().getGameTime();
    }

    public static void apply(LivingEntity entity) {
        entity.removeEffect(WEffects.TOXIC_GAS);
        entity.removeEffect(MobEffects.POISON);
        entity.removeEffect(MobEffects.WITHER);
        entity.removeEffect(MobEffects.CONFUSION);
        entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0, false, false, true));
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, false, false, true));
        entity.getPersistentData().putLong(IMMUNITY_TAG, entity.level().getGameTime() + IMMUNITY_TICKS);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            apply(player);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 20);
            level.playSound(null, player.blockPosition(), SoundEvents.BREWING_STAND_BREW,
                    SoundSource.PLAYERS, 0.7F, 1.35F);
            player.displayClientMessage(Component.translatable("message.warstuff.antidote.used")
                    .withStyle(ChatFormatting.GREEN), true);
            if (player instanceof ServerPlayer sp) {
                WTriggers.fire(sp, "hazard_antidote");
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player ally) || ally == player || !ally.isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer medic) {
            treatAlly(medic, ally, stack);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** Введение антидота товарищу (4.3.0). */
    public boolean treatAlly(ServerPlayer medic, Player ally, ItemStack stack) {
        if (!ally.isAlive() || stack.isEmpty()) return false;
        apply(ally);
        if (!medic.getAbilities().instabuild) {
            stack.shrink(1);
        }
        medic.getCooldowns().addCooldown(this, 20);
        if (medic.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.4, ally.getZ(),
                    5, 0.35, 0.3, 0.35, 0.02);
            sl.playSound(null, ally.blockPosition(), SoundEvents.BREWING_STAND_BREW,
                    SoundSource.PLAYERS, 0.7F, 1.35F);
        }
        Component itemName = getDescription();
        medic.displayClientMessage(Component.translatable("message.warstuff.medkit.treated_ally",
                ally.getDisplayName(), itemName).withStyle(ChatFormatting.GREEN), true);
        ally.displayClientMessage(Component.translatable("message.warstuff.medkit.treated_by",
                medic.getDisplayName(), itemName).withStyle(ChatFormatting.GREEN), true);
        WTriggers.fire(medic, "hazard_antidote");
        WTriggers.fire(medic, "coop_medic");
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(TOOLTIP_KEY));
        tooltip.add(WTooltip.hint("tooltip.warstuff.medkit_ally"));
    }
}
