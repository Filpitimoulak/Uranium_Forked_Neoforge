package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.widget.Link;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

final class ModMenu {
   private static final String ID = "modmenu";

   private ModMenu() {
   }

   private static Class<?> api() throws ClassNotFoundException {
      return Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
   }

   static @Nullable Link link(Consumer<Screen> open, Screen parent) {
      String text = OtherMods.ask("modmenu", () -> ((Component)api().getMethod("createModsButtonText").invoke(null)).getString());
      return text == null ? null : new Link("uranium.options.mods", Words.areOurs() ? Words.ours("uranium.options.mods") : text, () -> {
         Screen screen = OtherMods.ask("modmenu", () -> (Screen)api().getMethod("createModsScreen", Screen.class).invoke(null, parent));
         if (screen != null) {
            open.accept(screen);
         }
      });
   }
}
