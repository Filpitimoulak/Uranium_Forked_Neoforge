package dev.uranium.mixin.generation.regions;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The part of the world that one step of one chunk sees. The game makes a new one for each step: it looks up all 289 chunks around and sorts the attributes of
 * every biome. Most steps only want the chunks beside theirs and those that a building begins in, and hardly any plant asks for an attribute.
 */
@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin {
   /** Null if everything was looked up at once. The step that runs holds on to these chunks, and those it needs are done before it begins, so later the answer is the same. */
   @Unique
   private @Nullable StaticCache2D<GenerationChunkHolder> uranium$holders;
   /** Null as long as the attributes come from the game itself or nobody has asked. */
   @Unique
   private volatile @Nullable EnvironmentAttributeSystem uranium$attributes;
   @Unique
   private boolean uranium$isLate;
   @Shadow
   @Final
   private ChunkStep generatingStep;
   @Shadow
   @Final
   private ChunkAccess center;

   @WrapOperation(
      method = "<init>",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/StaticCache2D;map(Lnet/minecraft/util/StaticCache2D$MappingFunction;)Lnet/minecraft/util/StaticCache2D;"
      )
   )
   private StaticCache2D<ChunkAccess> uranium$onlyClose(
      StaticCache2D<GenerationChunkHolder> holders,
      StaticCache2D.MappingFunction<GenerationChunkHolder, ChunkAccess> look,
      Operation<StaticCache2D<ChunkAccess>> original,
      @Local(argsOnly = true) ChunkStep step,
      @Local(argsOnly = true) ChunkAccess middle
   ) {
      // This one asks for all of them.
      if (step.targetStatus() == ChunkStatus.STRUCTURE_REFERENCES) {
         return original.call(holders, look);
      }

      this.uranium$holders = holders;
      int middleX = middle.getPos().x();
      int middleZ = middle.getPos().z();
      StaticCache2D.MappingFunction<GenerationChunkHolder, ChunkAccess> close = (holder, x, z) -> Math.abs(x - middleX) <= 1 && Math.abs(z - middleZ) <= 1
         ? look.apply(holder, x, z)
         : null;
      return original.call(holders, close);
   }

   /** Only reached within the distance that the step may look at. What is null after this ends in the game's own error. */
   @ModifyExpressionValue(
      method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/StaticCache2D;get(II)Ljava/lang/Object;")
   )
   private @Nullable Object uranium$lookNow(@Nullable Object chunk, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int z) {
      if (chunk != null || this.uranium$holders == null) {
         return chunk;
      }

      ChunkStatus status = this.generatingStep.directDependencies().get(this.center.getPos().getChessboardDistance(x, z));
      return this.uranium$holders.get(x, z).getChunkIfPresentUnchecked(status);
   }

   @WrapOperation(
      method = "<init>",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;addStaticLayers(Lnet/minecraft/world/level/LevelAccessor;)Lnet/minecraft/world/attribute/EnvironmentAttributeSystem$Builder;"
      )
   )
   private EnvironmentAttributeSystem.Builder uranium$noAttributesYet(
      EnvironmentAttributeSystem.Builder builder, LevelAccessor region, Operation<EnvironmentAttributeSystem.Builder> original
   ) {
      this.uranium$isLate = true;
      return builder;
   }

   @Inject(method = "environmentAttributes", at = @At("HEAD"), cancellable = true)
   private void uranium$attributesNow(CallbackInfoReturnable<EnvironmentAttributeReader> cir) {
      if (this.uranium$isLate) {
         EnvironmentAttributeSystem attributes = this.uranium$attributes;
         if (attributes == null) {
            synchronized (this) {
               attributes = this.uranium$attributes;
               if (attributes == null) {
                  attributes = EnvironmentAttributeSystem.builder().addStaticLayers((WorldGenRegion)(Object)this).build();
                  this.uranium$attributes = attributes;
               }
            }
         }

         cir.setReturnValue(attributes);
      }
   }
}
