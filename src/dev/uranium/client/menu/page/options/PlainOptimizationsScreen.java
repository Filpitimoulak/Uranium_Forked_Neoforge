package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.preview.PreviewedScreen;
import dev.uranium.module.Module;
import dev.uranium.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The list of optimizations in Minecraft's own look. */
final class PlainOptimizationsScreen extends PreviewedScreen {
   private static final int RED = -2142128;
   private final LinearLayout header = LinearLayout.vertical().spacing(2);
   private StringWidget notice;

   PlainOptimizationsScreen(Screen parent, Options options) {
      super(parent, options, Component.translatable("uranium.optimizations"));
   }

   @Override
   protected void addTitle() {
      this.header.defaultCellSetting().alignHorizontallyCenter().alignVerticallyMiddle();
      this.header.addChild(new StringWidget(this.title, this.font));
      this.notice = this.header.addChild(new StringWidget(Component.empty(), this.font).setMaxWidth(310));
      this.say(Optimizations.needsRestart() ? Component.translatable("uranium.optimizations.restart").getString() : "");
      this.layout.addToHeader(this.header);
   }

   private void say(String text) {
      this.notice.setMessage(Component.literal(text).withColor(RED));
      this.notice.setVisible(!text.isEmpty());
   }

   @Override
   protected void addOptions() {
      String group = "";
      List<OptionInstance<?>> options = new ArrayList<>();

      for (Module module : Optimizations.all()) {
         if (!module.group().equals(group)) {
            this.flush(options);
            group = module.group();
            this.list.addHeader(Component.literal(Modules.groupName(group)).withStyle(ChatFormatting.UNDERLINE, ChatFormatting.BOLD));
         }

         options.add(this.option(module));
      }

      this.flush(options);
   }

   private void flush(List<OptionInstance<?>> options) {
      this.list.addSmall(options.toArray(OptionInstance[]::new));
      options.clear();
   }

   private OptionInstance<Boolean> option(Module module) {
      return OptionInstance.createBoolean(
         module.name(), OptionInstance.cachedConstantTooltip(Component.literal(Optimizations.describe(module))), Optimizations.isWanted(module), on -> {
            this.say(Optimizations.choose(module, on));
            this.repositionElements();
         }
      );
   }
}
