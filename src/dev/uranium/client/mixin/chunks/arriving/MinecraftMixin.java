package dev.uranium.client.mixin.chunks.arriving;

import dev.uranium.compat.PassesOn;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.client.chunk.Helpings;
import dev.uranium.client.chunk.WaitingChunks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.PacketProcessor;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
   @Shadow
   public @Nullable ClientLevel level;
   @Unique
   private final Helpings uranium$helpings = new Helpings();

   @Shadow
   public abstract boolean hasSingleplayerServer();

   /** A tick finds everything done, as before. On a server nobody knows what waits behind a chunk, so there nothing changes. */
   @PassesOn("The other way calls it too, by handleFew.")
   @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V"))
   private void uranium$fewChunks(PacketProcessor packets, Operation<Void> original, @Local(ordinal = 0) int ticksToDo) {
      long now = Util.getNanos();
      this.uranium$helpings.nextFrame(now);
      if (ticksToDo == 0 && this.level != null && this.hasSingleplayerServer()) {
         ((WaitingChunks)packets).uranium$handleFew(this.uranium$helpings, now, () -> original.call(packets));
      } else {
         original.call(packets);
      }
   }
}
