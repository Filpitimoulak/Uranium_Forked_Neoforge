package dev.uranium.mixin.world.redstone_wire;

import dev.uranium.world.WirePower;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
   @Shadow
   @Final
   private Level level;

   /** Before the block is written: whatever is asked from inside this method already sees the new one. */
   @Inject(method = "setBlockState", at = @At("HEAD"))
   private void uranium$wiresAskAnew(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
      if (this.level instanceof WirePower.Keeps keeps) {
         keeps.uranium$wires().blockChanges();
      }
   }
}
