package dev.uranium.client.mixin.distant.land;

import dev.uranium.client.distant.ChunkStamp;
import dev.uranium.client.distant.ReplayLand;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin implements ChunkStamp {
   @Unique
   private static long uranium$last;
   @Shadow
   @Final
   private Level level;
   @Unique
   private long uranium$stamp;

   /** At the start: nothing looks at a chunk in the middle of this, and it has several ends. */
   @Inject(method = "setBlockState", at = @At("HEAD"))
   private void uranium$blockChanges(CallbackInfoReturnable<?> cir) {
      this.uranium$change();
   }

   @Inject(method = "replaceWithPacketData", at = @At("HEAD"))
   private void uranium$allChanges(CallbackInfo ci) {
      if (this.level instanceof ClientLevel) {
         this.uranium$change();
      } else {
         ReplayLand.reset((LevelChunk)(Object)this);
      }
   }

   /** No stamp for the server's chunks: other threads change those, and nobody asks for theirs. Only distant land of a replay follows them. */
   @Unique
   private void uranium$change() {
      if (this.level instanceof ClientLevel) {
         this.uranium$stamp = ++uranium$last;
      } else {
         ReplayLand.change((LevelChunk)(Object)this);
      }
   }

   @Override
   public long uranium$stamp() {
      return this.uranium$stamp;
   }
}
