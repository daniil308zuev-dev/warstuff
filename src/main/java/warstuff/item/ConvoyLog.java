package warstuff.item;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;
import warstuff.worldgen.ConvoyHistory;

public final class ConvoyLog extends Item {
    private static final String KEY = "ws_convoy";
    private static final String ROUTES = "ws_routes";
    private final boolean journal;

    public ConvoyLog(Properties properties, boolean journal) {
        super(properties.stacksTo(1));
        this.journal = journal;
    }

    public enum Role {
        DRIVER, COMMANDER, SIGNAL, SCOUT;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Role read(String name) {
            for (Role role : values()) if (role.key().equals(name)) return role;
            return DRIVER;
        }
    }

    public record Route(BlockPos wheel, Direction right, int distance, int serial, Role role) {
        public net.minecraft.network.chat.MutableComponent signature() {
            return Component.translatable("convoy.warstuff." + role.key(), number());
        }

        public String number() { return String.format(Locale.ROOT, "%03d", serial); }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Wheel", wheel.asLong());
            tag.putInt("Right", right.get2DDataValue());
            tag.putInt("Distance", distance);
            tag.putInt("Serial", serial);
            tag.putString("Role", role.key());
            return tag;
        }

        public static Route load(CompoundTag tag) {
            return new Route(BlockPos.of(tag.getLong("Wheel")), Direction.from2DDataValue(tag.getInt("Right") & 3),
                    tag.getInt("Distance"), tag.getInt("Serial"), Role.read(tag.getString("Role")));
        }

        public ItemStack paper(boolean diary) {
            ItemStack stack = new ItemStack((diary ? WItems.LOGBOOK : WItems.DOG_TAG).get());
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, save()));
            return stack;
        }
    }

    private static Route route(ItemStack stack) {
        var tag = ReconNotes.getTag(stack).getCompound(KEY);
        return tag.contains("Wheel") ? Route.load(tag) : null;
    }

    public static boolean relay(ServerPlayer player, ItemStack stack) {
        if (!stack.is(WItems.LOGBOOK.get()) || player.level().dimension() != Level.OVERWORLD) return false;
        Route r = route(stack);
        if (r == null || r.role != Role.SIGNAL || !player.blockPosition().closerThan(r.wheel, 64)
                || ConvoyHistory.get(player.serverLevel()).destroyed(r.wheel.asLong())) return false;
        player.displayClientMessage(Component.translatable("convoy.warstuff.relay", r.number(), r.distance), true);
        return true;
    }

    private static CompoundTag history(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static void record(ServerPlayer player, Route route, BlockPos dug) {
        if (player.level().dimension() != Level.OVERWORLD) return;
        CompoundTag data = history(player);
        CompoundTag routes = data.getCompound(ROUTES);
        String key = Long.toString(route.wheel.asLong());
        if (!routes.contains(key) && routes.size() >= 64) {
            String oldest = routes.getAllKeys().stream().min(java.util.Comparator.comparingLong(
                    k -> routes.getCompound(k).getLong("Time"))).orElseThrow();
            routes.remove(oldest);
        }
        if (dug != null || !routes.contains(key)) {
            CompoundTag entry = route.save();
            entry.putLong("Time", player.level().getGameTime());
            if (dug != null) entry.putLong("Found", dug.asLong());
            routes.put(key, entry);
            data.put(ROUTES, routes);
        }
        var map = ReconNotes.find(player);
        if (!map.isEmpty()) transfer(player, map);
    }

    public static CompoundTag routes(ItemStack stack) {
        return ReconNotes.getTag(stack).getCompound(ROUTES);
    }

    public static void transfer(ServerPlayer player, ItemStack map) {
        var data = history(player).getCompound(ROUTES);
        if (data.isEmpty() && !ReconNotes.getTag(map).contains(ROUTES)) return;
        CompoundTag merged = routes(map);
        boolean changed = false;
        for (String k : data.getAllKeys()) {
            if (merged.contains(k) && (merged.getCompound(k).contains("Found") || !data.getCompound(k).contains("Found"))) continue;
            if (merged.contains(k) || merged.size() < 96) {
                merged.put(k, data.getCompound(k).copy());
                changed = true;
            }
        }
        var lost = ConvoyHistory.get(player.serverLevel());
        for (String k : List.copyOf(merged.getAllKeys())) {
            var t = merged.getCompound(k);
            if (!t.contains("Found") && lost.destroyed(t.getLong("Wheel"))) {
                merged.remove(k);
                data.remove(k);
                changed = true;
            }
        }
        if (changed) CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> tag.put(ROUTES, merged));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Route r = route(stack);
        if (r == null) return InteractionResultHolder.pass(stack);
        if (!journal) {
            if (player instanceof ServerPlayer sp) {
                warstuff.registry.WTriggers.fire(sp, "convoy_tag", r.role.key());
                sp.displayClientMessage(r.signature(), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (player instanceof ServerPlayer sp) {
            if (level.dimension() != Level.OVERWORLD) {
                sp.displayClientMessage(Component.translatable("convoy.warstuff.dimension"), true);
            } else if (ConvoyHistory.get(sp.serverLevel()).destroyed(r.wheel.asLong())) {
                sp.displayClientMessage(Component.translatable("convoy.warstuff.lost"), true);
            } else {
                record(sp, r, null);
                warstuff.registry.WTriggers.fire(sp, "convoy_read");
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new warstuff.network.ConvoyLogPayload(r.serial, r.distance, r.role.key()));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Route r = route(stack);
        if (r != null) {
            lines.add(r.signature().withColor(0xe6b766));
            lines.add(Component.translatable(journal ? "convoy.warstuff.read" : "convoy.warstuff.inspect").withColor(0xb4baa3));
        }
    }
}
