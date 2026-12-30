package dev.uranium.client.mixin.menus.settings_button;

import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.menu.page.options.PlainVideoScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Next to a mod that brings video settings of its own, nobody sees the button in Minecraft's. Then there is one more among the options. */
@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin extends Screen {
   @Shadow
   @Final
   private Options options;

   private OptionsScreenMixin(Component title) {
      super(title);
   }

   @Inject(
      method = "init",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToContents(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"
      ),
      require = 0
   )
   private void uranium$addButton(CallbackInfo info, @Local GridLayout.RowHelper rows) {
      if (FabricLoader.getInstance().isModLoaded("sodium") || FabricLoader.getInstance().isModLoaded("vulkanmod")) {
         rows.addChild(
            Button.builder(Component.translatable("uranium.settings.button"), button -> this.minecraft.gui.setScreen(new PlainVideoScreen(this, this.options)))
               .build()
         );
      }
   }
}
