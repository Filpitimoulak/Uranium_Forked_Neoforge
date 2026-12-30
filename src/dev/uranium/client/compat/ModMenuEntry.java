package dev.uranium.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.uranium.client.menu.page.Swap;

/** The button for the settings in Mod Menu's list. Only Mod Menu asks for this class, so it is never loaded without it. */
public final class ModMenuEntry implements ModMenuApi {
   @Override
   public ConfigScreenFactory<?> getModConfigScreenFactory() {
      return Swap::settings;
   }
}
