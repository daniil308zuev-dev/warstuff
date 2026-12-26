package warstuff.advancement;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import warstuff.WarStuff;
import warstuff.airdrop.AirdropLoot;
import warstuff.airdrop.RuinsLoot;
import warstuff.block.CampDeployer;
import warstuff.block.CampHatchBlock;
import warstuff.block.CampType;
import warstuff.registry.WItems;
import warstuff.registry.WBlocks;
import warstuff.registry.WTriggers;

/**
 * Игровые хуки достижений WarStuff (2.9), которым мало ванильных триггеров:
 *
 * <ul>
 *   <li>открытие сундука развёрнутого лагеря ({@code camp_looted});</li>
 *   <li>открытие люка или сундука сгенерированного бункера ({@code bunker_found},
 *       {@code bunker_looted});</li>
 *   <li>убийство моба ножом WarStuff ({@code knife_kill}).</li>
 * </ul>
 *
 * <p>Остальные события (лагеря, аптечки, еда, взрывчатка, светильник) шлются прямо из кода
 * соответствующих предметов и сущностей.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class AchievementEvents {
    private AchievementEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CHEST)) {
            CampType camp = CampDeployer.campTypeAtChest(level, pos);
            if (camp != null) {
                WTriggers.fire(player, "camp_looted", camp.name().toLowerCase(Locale.ROOT));
            } else if (CampDeployer.isGeneratedBunkerChest(level, pos)) {
                WTriggers.fire(player, "bunker_looted");
            } else if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && AirdropLoot.isAirdrop(chest)) {
                WTriggers.fire(player, "airdrop_opened");
            } else if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && RuinsLoot.isRuins(chest)) {
                WTriggers.fire(player, "ruins_looted");
            }
        } else if (state.is(WBlocks.WSUPPLYCRATE.get())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null && AirdropLoot.isAirdrop(blockEntity)) {
                WTriggers.fire(player, "airdrop_opened");
            } else if (blockEntity != null && RuinsLoot.isRuins(blockEntity)) {
                WTriggers.fire(player, "ruins_looted");
            } else if (CampDeployer.isGeneratedBunkerChest(level, pos)) {
                WTriggers.fire(player, "bunker_looted");
            }
        } else if (state.getBlock() instanceof CampHatchBlock) {
            if (CampDeployer.isGeneratedBunkerHatch(level, pos)) {
                WTriggers.fire(player, "bunker_found");
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        if (isKnife(weapon)) {
            String detail = BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath();
            WTriggers.fire(player, "knife_kill", detail);
        }
    }

    private static boolean isKnife(ItemStack stack) {
        return stack.is(WItems.KNIFE.get()) || stack.is(WItems.KNIFE2.get()) || stack.is(WItems.KNIFE3.get());
    }
}
