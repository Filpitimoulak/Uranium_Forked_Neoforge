package dev.uranium.client.mixin.view.debug_text;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.hud.SteadyLines;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
   @WrapOperation(
      method = "extractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntry;display(Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/chunk/LevelChunk;)V"
      )
   )
   private void uranium$askOnce(
      DebugScreenEntry entry, DebugScreenDisplayer displayer, @Nullable Level level, @Nullable LevelChunk client, @Nullable LevelChunk server, Operation<Void> original
   ) {
      if (!SteadyLines.show(entry, displayer, keeper -> original.call(entry, keeper, level, client, server))) {
         original.call(entry, displayer, level, client, server);
      }
   }

   @WrapOperation(
      method = {"extractRenderState", "formatChart"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;formatKeybind(Lnet/minecraft/client/KeyMapping;Lnet/minecraft/client/KeyMapping;)Ljava/lang/String;"
      )
   )
   private static String uranium$nameOnce(KeyMapping modifier, KeyMapping key, Operation<String> original) {
      return SteadyLines.key(modifier, key, () -> original.call(modifier, key));
   }
}
