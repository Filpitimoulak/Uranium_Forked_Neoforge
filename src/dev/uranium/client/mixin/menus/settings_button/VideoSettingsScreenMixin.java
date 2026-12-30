package dev.uranium.client.mixin.menus.settings_button;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.options.PlainVideoScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The way to Uranium's settings from Minecraft's own menus. */
@Mixin(VideoSettingsScreen.class)
abstract class VideoSettingsScreenMixin extends OptionsSubScreen {
   private VideoSettingsScreenMixin(Screen lastScreen, Options options, Component title) {
      super(lastScreen, options, title);
   }

   @Inject(method = "addOptions", at = @At("HEAD"), require = 0)
   private void uranium$addButton(CallbackInfo info) {
      this.list
         .addSmall(
            Button.builder(Component.translatable("uranium.settings.button"), button -> this.minecraft.gui.setScreen(new PlainVideoScreen(this, this.options)))
               .build(),
            PlainVideoScreen.styleButton(this)
         );
   }

   /** Shows Minecraft's own red line when the other menus only come with the next start. */
   @ModifyExpressionValue(
      method = {"addTitle", "tick"},
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;isRestartRequiredToApplyVideoSettings()Z"),
      require = 0
   )
   private boolean uranium$menusNeedRestart(boolean needed) {
      return needed || MenuStyle.needsRestart();
   }

   /** Uranium's GUI size also moves Minecraft's whole one, and this button would keep its old number. */
   @Override
   public void added() {
      super.added();
      if (this.list != null && this.list.findOption(this.options.guiScale()) instanceof CycleButton<?> button) {
         ((CycleButton<Integer>)button).setValue(this.options.guiScale().get());
      }
   }
}
