package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.uranium.client.menu.page.MenuStyle;
import dev.uranium.client.menu.page.Replaceable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
abstract class ScreenMixin implements Replaceable {
   @Unique
   private @Nullable Screen uranium$page;
   @Unique
   private boolean uranium$wanted;
   @Shadow
   @Final
   protected Minecraft minecraft;

   @Override
   public @Nullable Screen uranium$page() {
      return this.uranium$page;
   }

   @Override
   public void uranium$setPage(Screen page) {
      this.uranium$page = page;
   }

   @Override
   public boolean uranium$isWanted() {
      return this.uranium$wanted;
   }

   @Override
   public void uranium$want() {
      this.uranium$wanted = true;
   }

   @PassesOn("The player has chosen the look of Uranium's own menus.")
   @WrapWithCondition(
      method = "extractBlurredBackground",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blurBeforeThisStratum()V")
   )
   private boolean uranium$isThereSomethingToBlur(GuiGraphicsExtractor graphics) {
      return this.minecraft.level != null || !MenuStyle.isUranium();
   }
}
