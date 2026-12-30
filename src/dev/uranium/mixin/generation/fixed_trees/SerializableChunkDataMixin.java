package dev.uranium.mixin.generation.fixed_trees;

import dev.uranium.generation.trees.FixedTrees;
import dev.uranium.generation.trees.WaitingBlocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chunks at the edge of the made land are saved before they are finished. The game leaves out what it doesn't know, so it can still read them. */
@Mixin(SerializableChunkData.class)
abstract class SerializableChunkDataMixin {
   @Shadow
   @Final
   private PalettedContainerFactory containerFactory;
   @Unique
   private @Nullable WaitingBlocks uranium$waiting;

   @Inject(method = "copyOf", at = @At("RETURN"))
   private static void uranium$copy(ServerLevel level, ChunkAccess chunk, CallbackInfoReturnable<SerializableChunkData> cir) {
      ((SerializableChunkDataMixin)(Object)cir.getReturnValue()).uranium$waiting = WaitingBlocks.copyOf(chunk);
   }

   @Inject(method = "write", at = @At("RETURN"))
   private void uranium$write(CallbackInfoReturnable<CompoundTag> cir) {
      if (this.uranium$waiting != null) {
         this.uranium$waiting.write(cir.getReturnValue(), this.containerFactory);
      }
   }

   @Inject(method = "parse", at = @At("RETURN"))
   private static void uranium$parse(
      LevelHeightAccessor height, PalettedContainerFactory containers, CompoundTag tag, CallbackInfoReturnable<SerializableChunkData> cir
   ) {
      if (cir.getReturnValue() != null) {
         ((SerializableChunkDataMixin)(Object)cir.getReturnValue()).uranium$waiting = WaitingBlocks.read(tag, containers);
      }
   }

   @Inject(method = "read", at = @At("RETURN"))
   private void uranium$read(ServerLevel level, PoiManager poi, RegionStorageInfo info, ChunkPos pos, CallbackInfoReturnable<ProtoChunk> cir) {
      if (!WaitingBlocks.isOpen(cir.getReturnValue())) {
         return;
      }

      if (this.uranium$waiting == null) {
         FixedTrees.foundForeign();
      } else if (!this.uranium$waiting.isEmpty()) {
         this.uranium$waiting.fit(cir.getReturnValue());
         ((WaitingBlocks.Holder)cir.getReturnValue()).uranium$setWaiting(this.uranium$waiting);
      }
   }
}
