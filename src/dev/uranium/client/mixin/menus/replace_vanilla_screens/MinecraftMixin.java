package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import com.mojang.blaze3d.platform.InputConstants.Key;
import dev.uranium.client.menu.data.LastFrame;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.StartupScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Shadow
   @Final
   public DebugScreenEntryList debugEntries;
   @Shadow
   @Final
   private VanillaPackResources vanillaPackResources;

   @Redirect(
      method = "loadCriticalShaders",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;preloadUiShader(Lnet/minecraft/server/packs/resources/ResourceManager;)V"
      )
   )
   private void uranium$preloadMenuShader(ResourceManager vanilla) {
      StartupScreen.preloadShader(this.vanillaPackResources, vanilla);
   }

   @Inject(method = "handleGlobalKeyPress", at = @At("HEAD"), cancellable = true)
   private void uranium$chooseThisKeyInstead(Key key, boolean control, CallbackInfoReturnable<Boolean> info) {
      if (Minecraft.getInstance().gui.screen() instanceof Page page && page.menu().listening() != null) {
         info.setReturnValue(false);
      }
   }

   @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
   private void uranium$leaveWorld(CallbackInfo info) {
      if (MenuStyle.isUranium()) {
         LastFrame.leaving();
         this.debugEntries.setOverlayVisible(false);
      }
   }
}
