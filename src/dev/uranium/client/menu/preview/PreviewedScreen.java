package dev.uranium.client.menu.preview;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** One of Uranium's pages of settings in Minecraft's look whose settings can have a picture of before and after, see MinecraftLook. */
public abstract class PreviewedScreen extends OptionsSubScreen {
   /** The settings that can have pictures, by their name on Uranium's pages too, so both looks find the same pictures. */
   private final Map<AbstractWidget, String> settings = new LinkedHashMap<>();

   protected PreviewedScreen(@Nullable Screen parent, Options options, Component title) {
      super(parent, options, title);
   }

   /** setting: its name in previews.txt. Without pictures there it keeps its description alone. */
   protected final void preview(String setting, AbstractWidget widget) {
      this.settings.put(widget, setting);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics) {
      super.extractRenderState(graphics);
      MinecraftLook.paint(this, this.list, this.settings, graphics);
   }

   @Override
   public void removed() {
      super.removed();
      MinecraftLook.away(this);
   }
}
