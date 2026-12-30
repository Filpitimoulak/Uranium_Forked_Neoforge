package dev.uranium.client.mixin.entities.bubble_search;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.Bubbles;
import dev.uranium.compat.StandsInFor;
import java.util.stream.Stream;
import net.minecraft.client.resources.sounds.BubbleColumnAmbientSoundHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor({"net.minecraft.world.level.LevelReader.getBlockStatesIfLoaded", "net.minecraft.world.level.BlockGetter.getBlockStates"})
@Mixin(BubbleColumnAmbientSoundHandler.class)
abstract class BubbleColumnAmbientSoundHandlerMixin {
   /** Nearly always there is none. Then a plain loop finds that out, without a stream over the blocks. */
   @WrapOperation(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockStatesIfLoaded(Lnet/minecraft/world/phys/AABB;)Ljava/util/stream/Stream;")
   )
   private Stream<BlockState> uranium$lookFirst(Level level, AABB box, Operation<Stream<BlockState>> original) {
      return Bubbles.areNone(level, box) ? Stream.empty() : original.call(level, box);
   }
}
