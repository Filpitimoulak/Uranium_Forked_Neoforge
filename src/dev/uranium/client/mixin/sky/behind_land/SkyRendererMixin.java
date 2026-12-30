package dev.uranium.client.mixin.sky.behind_land;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.uranium.client.sky.SkyBehindLand;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
   @PassesOn("Drawn a little later in the same pass.")
   @WrapMethod(method = "render")
   private void uranium$waitForLand(SkyRenderState state, RenderPass pass, Vector4f fogColor, Operation<Void> original) {
      if (!SkyBehindLand.postpone(pass, () -> original.call(state, pass, fogColor))) {
         original.call(state, pass, fogColor);
      }
   }
}
