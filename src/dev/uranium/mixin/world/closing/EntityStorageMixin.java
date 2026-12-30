package dev.uranium.mixin.world.closing;

import dev.uranium.thread.OneByOne;
import java.util.concurrent.Executor;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The mobs of loaded chunks are read one chunk after the other on the server's thread. While the server stops it does everything at once, so each of them began the next
 * one inside itself. With some thousand left, after a very fast flight, that ended in a StackOverflowError: the last save, closing the files and the lock of the world were left out.
 */
@Mixin(EntityStorage.class)
abstract class EntityStorageMixin {
   @ModifyArg(
      method = "<init>",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/thread/ConsecutiveExecutor;<init>(Ljava/util/concurrent/Executor;Ljava/lang/String;)V"),
      index = 0
   )
   private Executor uranium$oneByOne(Executor server) {
      return new OneByOne(server);
   }
}
