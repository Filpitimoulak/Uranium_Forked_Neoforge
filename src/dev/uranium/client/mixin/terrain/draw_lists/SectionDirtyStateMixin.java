package dev.uranium.client.mixin.terrain.draw_lists;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.uranium.client.terrain.ChangeLog;
import net.minecraft.client.SectionUpdateTracker.SectionDirtyState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionDirtyState.class)
abstract class SectionDirtyStateMixin {
   @Shadow
   private boolean isDirty;

   @Inject(method = "setDirty", at = @At("HEAD"))
   private void uranium$before(CallbackInfo ci, @Share("known") LocalBooleanRef known) {
      known.set(this.isDirty && ChangeLog.LEAVES_OUT_KNOWN);
   }

   /** Whoever keeps a list of changed sections has this one already. A list only asks whether a section is changed, not how often. */
   @Inject(method = "setDirty", at = @At("RETURN"))
   private void uranium$onDirty(CallbackInfo ci, @Share("known") LocalBooleanRef known) {
      if (!known.get()) {
         ChangeLog.DIRTY.add(this);
      }
   }

   /** Always: it stands for another place now, also if it was changed before. */
   @Inject(method = "setSectionNode", at = @At("RETURN"))
   private void uranium$onMove(CallbackInfo ci) {
      ChangeLog.DIRTY.add(this);
   }
}
