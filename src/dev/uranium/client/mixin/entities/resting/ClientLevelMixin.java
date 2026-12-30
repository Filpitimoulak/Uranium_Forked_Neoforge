package dev.uranium.client.mixin.entities.resting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.entity.RestingAnimals;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
@StandsInFor({
      "net.minecraft.world.entity.Entity.tick",
      "net.minecraft.world.entity.Entity.baseTick",
      "net.minecraft.world.entity.Entity.computeSpeed",
      "net.minecraft.world.entity.Entity.updateFluidInteraction",
      "net.minecraft.world.entity.Entity.getFluidInteractionBox",
      "net.minecraft.world.entity.Entity.updateSwimming",
      "net.minecraft.world.entity.Entity.clearFire",
      "net.minecraft.world.entity.Entity.checkBelowWorld",
      "net.minecraft.world.entity.EntityFluidInteraction.update",
      "net.minecraft.world.entity.LivingEntity.tick",
      "net.minecraft.world.entity.LivingEntity.baseTick",
      "net.minecraft.world.entity.LivingEntity.tickEffects",
      "net.minecraft.world.entity.LivingEntity.aiStep",
      "net.minecraft.world.entity.LivingEntity.applyInput",
      "net.minecraft.world.entity.LivingEntity.calculateEntityAnimation",
      "net.minecraft.world.entity.LivingEntity.updateWalkAnimation",
      "net.minecraft.world.entity.LivingEntity.pushEntities",
      "net.minecraft.world.entity.LivingEntity.updateSwimAmount",
      "net.minecraft.world.entity.LivingEntity.refreshDirtyAttributes",
      "net.minecraft.world.entity.Mob.tick",
      "net.minecraft.world.entity.Mob.baseTick",
      "net.minecraft.world.entity.Mob.aiStep",
      "net.minecraft.world.entity.Mob.tickHeadTurn",
      "net.minecraft.world.entity.AgeableMob.aiStep",
      "net.minecraft.world.entity.animal.Animal.aiStep",
      "net.minecraft.world.entity.animal.sheep.Sheep.aiStep",
      "net.minecraft.world.entity.animal.chicken.Chicken.aiStep",
      "net.minecraft.world.entity.animal.rabbit.Rabbit.baseTick",
      "net.minecraft.world.entity.animal.rabbit.Rabbit.aiStep"
   })
abstract class ClientLevelMixin {
   @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
   private void uranium$onlyWhatChanges(Entity entity, Operation<Void> original) {
      if (!RestingAnimals.tick(entity)) {
         original.call(entity);
      }
   }
}
