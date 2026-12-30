package dev.uranium.client.mixin.chunks.upload_copies;

import com.mojang.blaze3d.vertex.StagingBuffer;
import dev.uranium.client.chunk.StagingPlaces;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionRenderDispatcher.class)
abstract class SectionRenderDispatcherMixin implements StagingPlaces.Owner {
   @Shadow
   @Final
   private StagingBuffer stagingBuffer;

   @Override
   public StagingBuffer uranium$stagingBuffer() {
      return this.stagingBuffer;
   }

   @Inject(method = "dispose", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/StagingBuffer;close()V"))
   private void uranium$waitForCopies(CallbackInfo ci) {
      ((StagingPlaces)this.stagingBuffer).uranium$shut();
   }
}
