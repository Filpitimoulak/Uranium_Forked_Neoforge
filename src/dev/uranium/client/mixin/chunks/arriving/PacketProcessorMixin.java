package dev.uranium.client.mixin.chunks.arriving;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.chunk.Helpings;
import dev.uranium.client.chunk.WaitingChunks;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PacketProcessor.class)
abstract class PacketProcessorMixin implements WaitingChunks {
   /** Counted by the thread that brings them, before they are in the queue. So it can be one too high for a moment, never too low. */
   @Unique
   private final AtomicInteger uranium$chunks = new AtomicInteger();
   @Unique
   private int uranium$left = Integer.MAX_VALUE;
   @Unique
   private boolean uranium$someWait;
   @Unique
   private long uranium$waitingSince;

   @Inject(method = "scheduleIfPossible", at = @At(value = "INVOKE", target = "Ljava/util/Queue;add(Ljava/lang/Object;)Z"))
   private void uranium$count(PacketListener listener, Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundLevelChunkWithLightPacket) {
         this.uranium$chunks.incrementAndGet();
      }
   }

   @Override
   public void uranium$handleFew(Helpings helpings, long now, Runnable handle) {
      if (!this.uranium$someWait || now - this.uranium$waitingSince < Helpings.LONGEST) {
         this.uranium$left = helpings.share(this.uranium$chunks.get());
      }

      boolean waited = this.uranium$someWait;
      try {
         handle.run();
      } finally {
         this.uranium$left = Integer.MAX_VALUE;
      }

      if (this.uranium$someWait && !waited) {
         this.uranium$waitingSince = now;
      }
   }

   /** Also when somebody else has all of them handled: then nobody waits any more. */
   @Inject(method = "processQueuedPackets", at = @At("HEAD"))
   private void uranium$begin(CallbackInfo ci) {
      this.uranium$someWait = false;
   }

   @WrapOperation(method = "processQueuedPackets", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
   private boolean uranium$stopBeforeOneTooMany(Queue<?> queue, Operation<Boolean> original) {
      if (this.uranium$left <= 0 && uranium$isChunk(queue.peek())) {
         this.uranium$someWait = true;
         return true;
      }

      return original.call(queue);
   }

   @WrapOperation(method = "processQueuedPackets", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"))
   private Object uranium$taken(Queue<?> queue, Operation<Object> original) {
      Object next = original.call(queue);
      if (uranium$isChunk(next)) {
         this.uranium$chunks.decrementAndGet();
         this.uranium$left--;
      }

      return next;
   }

   @Unique
   private static boolean uranium$isChunk(@Nullable Object next) {
      // NeoForge also puts tasks of its own into the queue, which hold no packet.
      return next instanceof ListenerAndPacketAccessor entry && entry.uranium$packet() instanceof ClientboundLevelChunkWithLightPacket;
   }
}
