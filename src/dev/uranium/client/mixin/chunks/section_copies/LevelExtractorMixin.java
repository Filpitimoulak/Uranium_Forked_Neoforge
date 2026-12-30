package dev.uranium.client.mixin.chunks.section_copies;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.chunk.NewSections;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
   @Unique
   private final NewSections uranium$newSections = new NewSections();

   @Inject(method = "extract", at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/chunk/RenderRegionCache;"))
   private void uranium$nextFrame(CallbackInfo ci) {
      this.uranium$newSections.nextFrame(Util.getNanos());
   }

   /** The game only asks this for sections without a mesh. Those that are in the picture already are built again at once, as before. */
   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker;hasAllNeighbors(Lnet/minecraft/client/multiplayer/ClientLevel;J)Z")
   )
   private boolean uranium$fewNewOnes(
      SectionUpdateTracker tracker, ClientLevel level, long section, Operation<Boolean> original, @Local SectionUpdateTracker.SectionDirtyState state
   ) {
      if (!state.isDirtyFromPlayer() && !this.uranium$newSections.mayTake(Util.getNanos())) {
         return false;
      }

      boolean ready = original.call(tracker, level, section);
      if (ready) {
         this.uranium$newSections.took();
      }

      return ready;
   }
}
