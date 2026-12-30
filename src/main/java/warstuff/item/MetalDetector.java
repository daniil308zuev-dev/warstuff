package warstuff.item;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import warstuff.block.ConvoyCache;
import warstuff.block.ConvoyCacheEntity;
import warstuff.registry.WSounds;
import warstuff.worldgen.ConvoyRoute;

public final class MetalDetector extends Item {
    public MetalDetector(Properties p) { super(p.stacksTo(1)); }

    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 72000; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    public static int scan(Level level, BlockPos p) {
        int best = 0;
        for (int x = (p.getX() - 12) >> 4; x <= (p.getX() + 12) >> 4; x++) {
            for (int z = (p.getZ() - 12) >> 4; z <= (p.getZ() + 12) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ConvoyCacheEntity box) || box.isRemoved()
                            || box.getBlockState().getValue(ConvoyCache.OPEN)) continue;
                    var q = box.getBlockPos();
                    if (Math.abs(p.getY() - q.getY()) > 6) continue;
                    best = Math.max(best, ConvoyRoute.signal(q.getX() - p.getX(), q.getZ() - p.getZ()));
                }
            }
        }
        return best;
    }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!level.isClientSide || !(user instanceof Player player) || !player.isLocalPlayer()) return;
        int t = getUseDuration(stack, user) - remaining;
        if (t % 2 != 0) return;
        int s = scan(level, user.blockPosition());
        if (s == 0) return;
        boolean ping = switch (s) {
            case 1 -> t % 24 == 0;
            case 2 -> t % 12 == 0;
            case 3 -> t % 6 == 0;
            default -> t % 12 == 0 || t % 12 == 4;
        };
        if (ping) level.playLocalSound(user.getX(), user.getY(), user.getZ(), WSounds.RADIO_PING.get(),
                SoundSource.PLAYERS, .22F, .82F + .18F * s, false);
    }
}
