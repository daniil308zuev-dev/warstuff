package warstuff.item;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.registry.WSounds;
import warstuff.worldgen.ComplexSignals;

public final class FieldRadioItem extends Item {
    private static final int MAX_COOLDOWN = 20;
    private static final String KEY_STRENGTH = "ws_radio_strength";
    private static final String KEY_BEARING = "ws_radio_bearing";

    private static final String DIMENSION = "ws_radio_dimension";

    public FieldRadioItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                warstuff.coop.SquadRadioState.get(server).syncPlayer(server, sp, true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, MAX_COOLDOWN);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp
                && ConvoyLog.relay(sp, player.getItemInHand(hand == InteractionHand.MAIN_HAND
                        ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND))) {
            sp.playNotifySound(WSounds.RADIO_STATIC.get(), SoundSource.PLAYERS, .36F, 1F);
            sp.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, .5F, 1.3F);
            return InteractionResultHolder.consume(stack);
        }
        BlockPos origin = player.blockPosition();
        BlockPos target = ComplexSignals.nearest(server, origin);
        Reading reading = target == null ? new Reading(0, 0) : measure(origin, target);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(KEY_STRENGTH, reading.strength());
            tag.putInt(KEY_BEARING, reading.bearing());
            tag.putString(DIMENSION, level.dimension().location().toString());
        });

        int strength = reading.strength();
        if (level.dimension() == Level.OVERWORLD) {
            ItemStack map = ReconNotes.find(player);
            if (target != null && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                warstuff.worldgen.ReconSites.hint(sp, map, ReconNotes.Kind.COMPLEX, target);
            }
            ReconNotes.bearing(map, strength == 0 ? null
                    : new ReconNotes.Bearing(origin.getX(), origin.getZ(), reading.bearing(), strength));
        }
        String status = strength == 0 ? "miss" : strength == 5 ? "near" : "hit";
        player.displayClientMessage(Component.translatable("message.warstuff.radio." + status), true);
        player.playNotifySound(WSounds.RADIO_STATIC.get(), SoundSource.PLAYERS, .72F - .13F * strength, 1F);
        if (strength > 0) {
            player.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, .16F + .09F * strength, 1F);
        }
        return InteractionResultHolder.consume(stack);
    }

    public record Reading(int strength, int bearing) {
        public static final Reading EMPTY = new Reading(-1, 0);

        public int sector(float yaw) {
            return Math.floorMod(Math.round((bearing - yaw) / 45F), 8);
        }
    }

    public static Reading measure(BlockPos origin, BlockPos target) {
        int dx = target.getX() - origin.getX();
        int dz = target.getZ() - origin.getZ();
        double distance = Math.hypot(dx, dz);
        int strength = distance > ComplexSignals.RANGE ? 0 : distance > 224 ? 1
                : distance > 112 ? 2 : distance > 48 ? 3 : distance > 16 ? 4 : 5;
        int bearing = strength == 0 || strength == 5 ? 0 : (int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)));
        return new Reading(strength, bearing);
    }

    public static Reading read(ItemStack stack, Level level) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!level.dimension().location().toString().equals(tag.getString(DIMENSION))) {
            return Reading.EMPTY;
        }
        return new Reading(tag.getInt(KEY_STRENGTH), tag.getInt(KEY_BEARING));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint("tooltip.warstuff.radio"));
        tooltip.add(WTooltip.hint("tooltip.warstuff.radio_squad"));
    }
}
