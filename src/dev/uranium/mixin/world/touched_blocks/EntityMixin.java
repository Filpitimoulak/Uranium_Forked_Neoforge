package dev.uranium.mixin.world.touched_blocks;

import dev.uranium.compat.StandsInFor;
import dev.uranium.world.TouchedBlocks;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.Movement;
import net.minecraft.world.entity.InsideBlockEffectApplier.StepBasedCollector;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor(
   {
         "net.minecraft.world.level.block.state.BlockBehaviour.entityInside",
         "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase.entityInside",
         "net.minecraft.world.entity.Entity.onInsideBlock"
   }
)
@Mixin(Entity.class)
abstract class EntityMixin {
   @Shadow
   public double fallDistance;

   @Shadow
   public abstract Level level();

   @Shadow
   protected abstract AABB makeBoundingBox(Vec3 var1);

   @Inject(
      method = "checkInsideBlocks(Ljava/util/List;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void uranium$onlyIfItMatters(List<Movement> movements, StepBasedCollector effects, CallbackInfo ci) {
      if (!TouchedBlocks.needsAll((Entity)(Object)this)) {
         for (int i = 0; i < movements.size(); i++) {
            Movement movement = movements.get(i);
            if (TouchedBlocks.mayReact(this.level(), this.makeBoundingBox(movement.from()), this.makeBoundingBox(movement.to()), this.fallDistance != 0.0)) {
               return;
            }
         }

         ci.cancel();
      }
   }
}
