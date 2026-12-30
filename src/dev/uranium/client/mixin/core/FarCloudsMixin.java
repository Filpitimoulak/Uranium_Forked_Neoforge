package dev.uranium.client.mixin.core;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.sky.FarClouds;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.CloudRenderer.TextureData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
abstract class FarCloudsMixin {
   @Shadow
   private @Nullable TextureData texture;

   @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), require = 0)
   private void uranium$prepareFar(
      int color, CloudStatus status, float bottom, int range, Vec3 camera, long time, float partialTicks, CallbackInfo ci
   ) {
      TextureData texture = this.texture;
      if (texture != null) {
         FarClouds.prepare(
            texture.cells(), texture.width(), texture.height(), color, status == CloudStatus.FANCY, bottom, range, camera, time, partialTicks
         );
      }
   }

   @Inject(
      method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"), require = 0
   )
   private void uranium$drawFar(CloudStatus status, RenderPass pass, CallbackInfo ci) {
      if (this.texture != null) {
         FarClouds.draw(pass);
      }
   }
}
