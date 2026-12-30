package dev.uranium.client.menu.page.options;

import dev.uranium.Uranium;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

final class OtherMods {
   private static final Set<String> CHANGED = new HashSet<>();

   private OtherMods() {
   }

   static <T> @Nullable T ask(String mod, OtherMods.Question<T> question) {
      if (FabricLoader.getInstance().isModLoaded(mod) && !CHANGED.contains(mod)) {
         try {
            return question.ask();
         } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            CHANGED.add(mod);
            Uranium.LOGGER.warn("The mod {} is different from what the menus know, so its settings are left out", mod, e);
            return null;
         }
      } else {
         return null;
      }
   }

   @FunctionalInterface
   interface Question<T> {
      T ask() throws ReflectiveOperationException;
   }
}
