package warstuff.block;

import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.item.ConvoyLog;
import warstuff.item.ReconIntel;
import warstuff.item.ReconMapItem;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.WallMapOpenPayload;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;
import warstuff.worldgen.ReconSurvey;

/**
 * Общая настенная разведкарта штаба (4.2.0).
 *
 * <p>Хранит единый UUID рельефа ({@link ReconSurvey}), общую сводку меток/зацепок
 * и выбранную группой следующую цель. Просмотр карты никогда не засчитывает личные
 * достижения разведки.</p>
 */
public final class WallReconMapBlockEntity extends BlockEntity {
    private static final String KEY_BOARD_ID = "BoardId";
    private static final String KEY_MAP_TAG = "MapTag";
    private static final String KEY_HAS_TARGET = "HasTarget";
    private static final String KEY_TARGET_X = "TargetX";
    private static final String KEY_TARGET_Z = "TargetZ";
    private static final String KEY_TARGET_KIND = "TargetKind";
    private static final String KEY_SYNCED = "EverSynced";

    private UUID boardId = UUID.randomUUID();
    private CompoundTag mapData = new CompoundTag();
    private boolean hasTarget;
    private int targetX;
    private int targetZ;
    private int targetKind = -1;
    private boolean everSynced;

    public WallReconMapBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.WALL_RECON_MAP.get(), pos, state);
    }

    public UUID boardId() {
        return boardId;
    }

    public boolean hasTarget() {
        return hasTarget;
    }

    public int targetX() {
        return targetX;
    }

    public int targetZ() {
        return targetZ;
    }

    public int targetKind() {
        return targetKind;
    }

    public boolean everSynced() {
        return everSynced;
    }

    /** Возвращает ItemStack-представление общей карты (только для чтения меток и рендера). */
    public ItemStack boardStack() {
        ItemStack stack = new ItemStack(WItems.RECON_MAP.get());
        CompoundTag copy = mapData.copy();
        copy.putUUID("ws_recon_id", boardId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(copy));
        return stack;
    }

    public Component targetLabelComponent() {
        Kind k = ReconNotes.Kind.byOrdinal(targetKind);
        if (k != null) {
            return Component.translatable("gui.warstuff.map." + k.name().toLowerCase(Locale.ROOT));
        }
        return Component.translatable("gui.warstuff.wallmap.custom_point");
    }

    public void initializeTerrain(ServerLevel server) {
        if (server.dimension() != Level.OVERWORLD) return;
        ReconSurvey.sampleTerrainOnly(server, boardId, worldPosition);
        syncClient();
    }

    /**
     * Двусторонняя синхронизация личной разведкарты с настенной картой штаба.
     * НЕ выдаёт личные достижения разведки ({@code recon_visit} и т.п.)!
     */
    public void syncWithItem(ServerLevel server, ServerPlayer player, ItemStack personalMap) {
        if (!personalMap.is(WItems.RECON_MAP.get()) || server.dimension() != Level.OVERWORLD) return;
        UUID personalId = ReconMapItem.id(personalMap);
        if (personalId == null) {
            personalId = UUID.randomUUID();
            UUID finalId = personalId;
            CustomData.update(DataComponents.CUSTOM_DATA, personalMap, tag -> tag.putUUID("ws_recon_id", finalId));
        }
        ReconSurvey.sampleTerrainOnly(server, boardId, worldPosition);
        ReconSurvey.merge(server, personalId, boardId);
        ReconSurvey.merge(server, boardId, personalId);

        ItemStack board = boardStack();
        mergeNotes(personalMap, board);
        mergeNotes(board, personalMap);

        mapData = board.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        everSynced = true;
        if (hasTarget) {
            WTriggers.fire(player, "field_base_map");
        }
        syncClient();

        // Обновляем локальное окно рельефа на клиенте игрока для настенного рендера.
        sendSurveyTo(server, player);
        server.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 0.95F);
        int sites = ReconNotes.read(board).size();
        int leads = ReconIntel.read(board).size();
        player.displayClientMessage(Component.translatable("message.warstuff.wallmap.synced", sites, leads)
                .withStyle(ChatFormatting.GREEN), true);
    }

    private static void mergeNotes(ItemStack from, ItemStack to) {
        for (ReconNotes.Mark mark : ReconNotes.read(from)) {
            if (ReconNotes.add(to, mark.kind(), mark.x(), mark.z()) && !mark.kind().isManual()) {
                ReconIntel.clear(to, mark.kind(), mark.x(), mark.z());
            }
        }
        for (ReconIntel.Lead lead : ReconIntel.read(from)) {
            ReconIntel.hint(to, lead.kind(), lead.x(), lead.z());
        }
        ReconNotes.Bearing bearing = ReconNotes.bearing(from);
        if (bearing != null && ReconNotes.bearing(to) == null) {
            ReconNotes.bearing(to, bearing);
        }
        CompoundTag srcRoutes = ConvoyLog.routes(from);
        if (!srcRoutes.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, to, tag -> {
                CompoundTag dstRoutes = tag.getCompound("ws_convoys");
                for (String k : srcRoutes.getAllKeys()) {
                    if (!dstRoutes.contains(k) || srcRoutes.getCompound(k).contains("Found")) {
                        dstRoutes.put(k, srcRoutes.getCompound(k).copy());
                    }
                }
                tag.put("ws_convoys", dstRoutes);
            });
        }
    }

    /**
     * Открывает экран общей карты для любого игрока группы.
     * Намеренно НЕ вызывает никакие триггеры достижений!
     */
    public void openFor(ServerLevel server, ServerPlayer player) {
        if (server.dimension() != Level.OVERWORLD) return;
        ReconSurvey.sampleTerrainOnly(server, boardId, worldPosition);
        sendSurveyTo(server, player);
        PacketDistributor.sendToPlayer(player, new WallMapOpenPayload(
                worldPosition, boardId, mapData.copy(), hasTarget, targetX, targetZ, targetKind));
        server.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.65F, 1.0F);
    }

    public void setTarget(ServerLevel server, ServerPlayer player, boolean clear, int x, int z, int kindOrd) {
        if (server.dimension() != Level.OVERWORLD || !player.isAlive() || player.isSpectator()) return;
        if (player.blockPosition().distSqr(worldPosition) > 100.0) return;
        if (clear) {
            hasTarget = false;
            targetKind = -1;
            syncClient();
            player.displayClientMessage(Component.translatable("message.warstuff.wallmap.target_cleared")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        hasTarget = true;
        targetX = x;
        targetZ = z;
        targetKind = kindOrd;
        syncClient();
        if (everSynced) {
            WTriggers.fire(player, "field_base_map");
        }
        server.playSound(null, worldPosition, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                SoundSource.BLOCKS, 0.75F, 1.1F);
        player.displayClientMessage(Component.translatable("message.warstuff.wallmap.target_set",
                targetLabelComponent(), targetX, targetZ).withStyle(ChatFormatting.GOLD), true);
    }

    private void sendSurveyTo(ServerLevel server, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, ReconSurvey.snapshot(server, boardId, worldPosition));
    }

    private void syncClient() {
        setChanged();
        if (level instanceof ServerLevel server) {
            BlockState st = getBlockState();
            server.sendBlockUpdated(worldPosition, st, st, Block.UPDATE_ALL);
            var snap = ReconSurvey.snapshot(server, boardId, worldPosition);
            for (ServerPlayer sp : server.players()) {
                if (sp.blockPosition().distSqr(worldPosition) <= 1024.0) {
                    PacketDistributor.sendToPlayer(sp, snap);
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(KEY_BOARD_ID, boardId);
        tag.put(KEY_MAP_TAG, mapData.copy());
        tag.putBoolean(KEY_HAS_TARGET, hasTarget);
        tag.putInt(KEY_TARGET_X, targetX);
        tag.putInt(KEY_TARGET_Z, targetZ);
        tag.putInt(KEY_TARGET_KIND, targetKind);
        tag.putBoolean(KEY_SYNCED, everSynced);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(KEY_BOARD_ID)) boardId = tag.getUUID(KEY_BOARD_ID);
        mapData = tag.getCompound(KEY_MAP_TAG).copy();
        hasTarget = tag.getBoolean(KEY_HAS_TARGET);
        targetX = tag.getInt(KEY_TARGET_X);
        targetZ = tag.getInt(KEY_TARGET_Z);
        targetKind = tag.contains(KEY_TARGET_KIND) ? tag.getInt(KEY_TARGET_KIND) : -1;
        everSynced = tag.getBoolean(KEY_SYNCED);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
