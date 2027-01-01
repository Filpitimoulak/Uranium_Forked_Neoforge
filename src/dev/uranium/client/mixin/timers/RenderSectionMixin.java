package dev.uranium.client.mixin.timers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.timer.PassTimers;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSection.class)
abstract class RenderSectionMixin {
   @WrapOperation(method = "reset", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/ReentrantLock;lock()V"))
   private void uranium$wait(ReentrantLock lock, Operation<Void> original) {
      if (!lock.tryLock()) {
         PassTimers.enterChunkLock();

         try {
            original.call(lock);
         } finally {
            PassTimers.leave();
         }
      }
   }

   // The ones that take NeoForge's additional section renderers; those without them only hand over to them.
   @Inject(method = {"compileAsync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Ljava/util/List;)V", "compileSync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Ljava/util/List;)V"}, at = @At("HEAD"))
   private void uranium$handedOut(CallbackInfo ci) {
      PassTimers.sectionHandedOut();
   }
}
