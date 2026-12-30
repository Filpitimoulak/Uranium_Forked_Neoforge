package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.DistantLand;
import net.minecraft.client.gui.components.debug.DebugEntrySimplePerformanceImpactors;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F3 says it if the processor has to make far land alone, among the things that cost speed. Otherwise F3 stays as it is. */
@Mixin(DebugEntrySimplePerformanceImpactors.class)
abstract class DebugEntryMixin {
   @Inject(method = "display", at = @At("RETURN"))
   private void uranium$sayWhoMakesLand(DebugScreenDisplayer displayer, @Nullable Level level, @Nullable LevelChunk client, @Nullable LevelChunk server, CallbackInfo info) {
      String text = DistantLand.madeByProcessor();
      if (!text.isEmpty()) {
         displayer.addToGroup(DebugGroups.PERFORMANCE_IMPACTORS, text);
      }
   }
}
