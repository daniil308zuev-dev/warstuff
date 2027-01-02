package warstuff.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import warstuff.WConfig;
import warstuff.WarStuff;
import warstuff.registry.WItems;

/** Полевой справочник: обычная книга, текст которой берётся из перевода и меняется вместе с языком. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class FieldManual extends Item {
    private static final String GIVEN = "warstuff_manual_given";
    /** Главы по порядку. Каждая занимает одну страницу, оглавление стоит первым. */
    public static final List<String> CHAPTERS = List.of("sites", "chain", "recon", "grenades", "smoke", "flash",
            "mines", "generator", "noise", "safe", "gas", "knives", "repair", "medicine", "base", "settings");
    private static final int PER_CONTENTS = 8;

    public FieldManual(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Оглавление со ссылками, затем главы. */
    public static List<Component> pages() {
        int contents = (CHAPTERS.size() + PER_CONTENTS - 1) / PER_CONTENTS;
        List<Component> pages = new ArrayList<>();
        for (int first = 0; first < CHAPTERS.size(); first += PER_CONTENTS) {
            MutableComponent heading = Component.translatable("item.warstuff.field_manual")
                    .withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_GREEN);
            MutableComponent body = Component.empty().append(heading).append("\n\n");
            for (int i = first; i < Math.min(CHAPTERS.size(), first + PER_CONTENTS); i++) {
                int target = contents + i + 1;
                body.append(Component.translatable("guide.warstuff." + CHAPTERS.get(i) + ".title")
                        .withStyle(style -> style.withColor(ChatFormatting.DARK_BLUE)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, String.valueOf(target)))))
                        .append("\n");
            }
            pages.add(body);
        }
        for (String chapter : CHAPTERS) {
            pages.add(Component.empty()
                    .append(Component.translatable("guide.warstuff." + chapter + ".title")
                            .withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_GREEN))
                    .append("\n\n")
                    .append(Component.translatable("guide.warstuff." + chapter + ".text")));
        }
        return pages;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) warstuff.client.ManualScreen.open();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.warstuff.field_manual").withStyle(ChatFormatting.GRAY));
    }

    /** Один раз на игрока и мир. Отметка лежит в данных, которые переживают смерть. */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        CompoundTag saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!WConfig.giveManual() || saved.getBoolean(GIVEN)) return;
        saved.putBoolean(GIVEN, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, saved);
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(WItems.FIELD_MANUAL.get()));
    }
}
