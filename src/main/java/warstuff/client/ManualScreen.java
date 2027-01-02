package warstuff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import warstuff.item.FieldManual;

/** Открывает справочник на стандартном экране книги. */
public final class ManualScreen {
    private ManualScreen() {
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(FieldManual.pages())));
    }
}
