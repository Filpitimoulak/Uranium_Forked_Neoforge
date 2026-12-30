package dev.uranium.client.mixin.terrain.needed_texels;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.ShaderSource.CachedIncludeSource;
import dev.uranium.client.vulkan.NeededTexels;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
   @WrapOperation(
      method = {"loadInclude", "lambda$listAllIncludes$0"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;create(Lnet/minecraft/resources/Identifier;Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/ShaderSource$CachedIncludeSource;"
      )
   )
   private static CachedIncludeSource uranium$readLess(Identifier id, String source, Operation<CachedIncludeSource> create) {
      return create.call(id, NeededTexels.change(id, source));
   }
}
