package dev.uranium.client.mixin.view.joined_menus;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.vulkan.DepthClears;
import dev.uranium.client.vulkan.MenusInWorld;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The menus on screen go on in the pass of world and hand if that one is still open. */
@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
   @Shadow
   @Final
   private List<GuiRenderer.Draw> draws;

   @WrapOperation(
      method = "executeDrawRange",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;Lcom/mojang/renderpearl/api/textures/GpuTextureView;[Lcom/mojang/renderpearl/api/textures/GpuTextureView;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private RenderPass uranium$goOn(
      CommandEncoder encoder, Supplier<String> label, RenderPassLayout layout, GpuTextureView color, GpuTextureView[] more, Operation<RenderPass> original,
      @Local(argsOnly = true, ordinal = 0) int start, @Local(argsOnly = true, ordinal = 1) int end
   ) {
      GpuTextureView depth = more.length == 0 && layout.equals(RenderPassLayouts.COLOR_ONLY) && this.uranium$ignoreDepth(start, end) ? MenusInWorld.depthToGoOnWith(color) : null;
      if (depth == null) {
         return original.call(encoder, label, layout, color, more);
      }

      // Nobody here looks at the depth, so a clear that still waits can go on waiting for the next world.
      return DepthClears.keepWaiting(
         () -> encoder.createRenderPass(label, RenderPassLayouts.COLOR_DEPTH, color, Optional.empty(), depth, OptionalDouble.empty())
      );
   }

   @Unique
   private boolean uranium$ignoreDepth(int start, int end) {
      for (int i = start; i < end; i++) {
         if (!MenusInWorld.ignoresDepth(this.draws.get(i).pipeline())) {
            return false;
         }
      }

      return true;
   }
}
