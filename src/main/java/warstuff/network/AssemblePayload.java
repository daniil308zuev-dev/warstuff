package warstuff.network;

import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.item.MilitaryPaper;
import warstuff.item.MilitaryPaper.Sheet;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;
import warstuff.worldgen.ReconSites;

/** Слоты привязаны к инвентарю игрока. При закрытии окна возвращать предметы не требуется. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public record AssemblePayload(BlockPos table) implements CustomPacketPayload {
    public static final Type<AssemblePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "assemble_map"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AssemblePayload> STREAM_CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, AssemblePayload::table, AssemblePayload::new);

    @Override public Type<AssemblePayload> type() { return TYPE; }

    @SubscribeEvent
    public static void open(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !MilitaryPaper.fragment(event.getItemStack())
                || !event.getLevel().getBlockState(event.getPos()).is(Blocks.CARTOGRAPHY_TABLE)
                || player.isSpectator()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getLevel().isClientSide) warstuff.client.ReconDocuments.openTable(event.getPos());
    }

    public static EnumMap<Sheet, ItemStack> parts(Player player) {
        var items = new EnumMap<Sheet, ItemStack>(Sheet.class);
        // Сначала основной фрагмент, чтобы готовая карта заняла его место.
        var held = player.getMainHandItem();
        if (MilitaryPaper.fragment(held)) items.put(((MilitaryPaper)held.getItem()).sheet, held);
        for (ItemStack stack : player.getInventory().items) {
            if (MilitaryPaper.fragment(stack)) items.putIfAbsent(((MilitaryPaper)stack.getItem()).sheet, stack);
        }
        var offhand = player.getOffhandItem();
        if (MilitaryPaper.fragment(offhand)) items.putIfAbsent(((MilitaryPaper)offhand.getItem()).sheet, offhand);
        return items;
    }

    public static void handle(AssemblePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                || player.containerMenu != player.inventoryMenu || !MilitaryPaper.fragment(player.getMainHandItem())) return;
        var level = player.serverLevel();
        BlockPos pos = payload.table();
        if (!player.canInteractWithBlock(pos, 0) || !level.getWorldBorder().isWithinBounds(pos)
                || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                || !level.getBlockState(pos).is(Blocks.CARTOGRAPHY_TABLE)
                || !(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) return;
        if (assemble(player)) {
            player.playNotifySound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, .8F, 1F);
        }
    }

    public static boolean assemble(ServerPlayer player) {
        var pieces = parts(player);
        if (!MilitaryPaper.fragment(player.getMainHandItem()) || !pieces.keySet().containsAll(MilitaryPaper.PARTS)) return false;
        var map = new ItemStack(WItems.RECON_MAP.get());
        ReconSites.transfer(player, map);
        for (var piece : pieces.values()) piece.shrink(1);
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        player.getInventory().setChanged();
        WTriggers.fire(player, "recon_assembled");
        return true;
    }
}
