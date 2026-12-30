package dev.uranium.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The tick of an animal on the client that stands still. The server decides where it goes, so without a new place, damage, effects, riders or fluid most of the
 * game's tick writes back what is there already. This does only the rest: the counters, the sound now and then, turning the body, and the ends of movements.
 * Every step of the game's tick is either here or has a condition in {@link #isResting} under which it changes nothing. Anything else goes the game's way.
 */
public final class RestingAnimals {
   private static final int SPRINTING = 1 << 3, SWIMMING = 1 << 4, FALL_FLYING = 1 << 7, USING_ITEM = 1;

   private RestingAnimals() {
   }

   /** In place of entity.tick(). False: nothing was done, the game has to do it. */
   public static boolean tick(Entity entity) {
      Class<?> kind = entity.getClass();
      if (kind != Cow.class && kind != Pig.class && kind != Sheep.class && kind != Chicken.class && kind != Rabbit.class) {
         return false;
      }

      Animal animal = (Animal)entity;
      if (!isResting(animal) || nearPlayer(animal) || nearFluid(animal)) {
         return false;
      }

      // LivingEntity.baseTick and Entity.baseTick
      animal.swingState.tick();
      animal.lastKnownSpeed = Vec3.ZERO;
      animal.inBlockState = null;
      animal.extinguishSoundCooldown--;
      animal.wasInPowderSnow = animal.isInPowderSnow;
      animal.isInPowderSnow = false;
      animal.remainingFireTicks = Math.min(0, animal.remainingFireTicks);
      animal.yHeadRotO = animal.yHeadRot;
      animal.yBodyRotO = animal.yBodyRot;
      // Mob.baseTick
      if (animal.random.nextInt(1000) < animal.ambientSoundTime++) {
         animal.ambientSoundTime = -animal.getAmbientSoundInterval();
         animal.playAmbientSound();
      }

      // Rabbit.baseTick
      if (animal instanceof Rabbit rabbit) {
         rabbit.setupAnimationStates();
      }

      // LivingEntity.aiStep: the end of the last steps
      animal.walkAnimation.update(0.0F, 0.4F, animal.isBaby() ? 3.0F : 1.0F);
      if (animal instanceof Chicken chicken) {
         chicken.oFlap = chicken.flap;
         chicken.oFlapSpeed = chicken.flapSpeed;
         chicken.flapSpeed = Math.clamp(chicken.flapSpeed + -1.0F * 0.3F, 0.0F, 1.0F);
         chicken.flapping *= 0.9F;
         chicken.flap = chicken.flap + chicken.flapping * 2.0F;
      }

      // LivingEntity.tick, behind aiStep
      animal.bodyRotationControl.clientTick();
      animal.yRotO = near(animal.yRotO, animal.getYRot());
      animal.yBodyRotO = near(animal.yBodyRotO, animal.yBodyRot);
      animal.xRotO = near(animal.xRotO, animal.getXRot());
      animal.yHeadRotO = near(animal.yHeadRotO, animal.yHeadRot);
      animal.fallFlyTicks = 0;
      animal.elytraAnimationState.tick();
      // Mob.tick
      animal.overrideLookControl = false;
      return true;
   }

   /** What the game asks here comes from the fields first, because they are cheap, and from the data the server sends last. */
   private static boolean isResting(Animal animal) {
      Vec3 place = animal.position();
      if (animal.lastKnownPosition != place
         || animal.xo != place.x
         || animal.zo != place.z
         || animal.firstTick
         || !animal.getDeltaMovement().equals(Vec3.ZERO)
         || animal.vehicle != null
         || !animal.getPassengers().isEmpty()
         || animal.isRemoved()
         || animal.boardingCooldown > 0
         || animal.hurtTime > 0
         || animal.damageCooldownTime > 0
         || animal.lerpHeadSteps > 0
         || animal.noJumpDelay > 0
         || animal.jumping
         || animal.xxa != 0.0F
         || animal.zza != 0.0F
         || animal.swimAmount != 0.0F
         || animal.swimAmountO != 0.0F
         || animal.autoSpinAttackTicks > 0
         || animal.currentImpulseContextResetGraceTime > 0
         || animal.lastHurtByPlayerMemoryTime > 0
         || animal.lastHurtByPlayer != null
         || animal.lastHurtMob != null
         || animal.lastHurtByMob != null
         || animal.ageLockParticleTimer > 0
         || animal.inLove > 0
         || !animal.activeEffects.isEmpty()
         || !animal.getAttributes().getAttributesToUpdate().isEmpty()
         || !animal.equipment.isEmpty()
         || !animal.fluidInteraction.fluidTrackers.isEmpty()
         || place.y < animal.level().getMinY() - 64) {
         return false;
      }

      if (animal instanceof Rabbit rabbit) {
         if (rabbit.jumpTicks != 0 || rabbit.jumpDuration != 0) {
            return false;
         }
      } else if (animal instanceof Chicken) {
         if (!animal.onGround()) {
            return false;
         }
      } else if (animal instanceof Sheep sheep && sheep.eatAnimationTick > 0) {
         return false;
      }

      return (animal.entityData.get(Entity.DATA_SHARED_FLAGS_ID) & (SPRINTING | SWIMMING | FALL_FLYING)) == 0
         && (animal.entityData.get(net.minecraft.world.entity.LivingEntity.DATA_LIVING_ENTITY_FLAGS) & USING_ITEM) == 0
         && animal.hasPose(Pose.STANDING)
         && !animal.isDeadOrDying()
         && !animal.isSleeping()
         && animal.entityData.get(net.minecraft.world.entity.LivingEntity.DATA_EFFECT_PARTICLES).isEmpty()
         && !animal.is(EntityTypeTags.BURN_IN_DAYLIGHT);
   }

   /** On the client a mob only pushes the player in front of the screen. */
   private static boolean nearPlayer(Animal animal) {
      LocalPlayer player = Minecraft.getInstance().player;
      return player != null && player.getBoundingBox().intersects(animal.getBoundingBox());
   }

   /** The question the game asks before it looks at single blocks. Without a fluid in the sections around, it finds nothing and changes nothing. */
   private static boolean nearFluid(Animal animal) {
      AABB box = animal.getBoundingBox();
      return EntityFluidInteraction.hasFluidAndLoaded(
         animal.level(),
         Mth.floor(box.minX + 0.001) - 1,
         Mth.floor(box.minY + 0.001),
         Mth.floor(box.minZ + 0.001) - 1,
         Mth.ceil(box.maxX - 0.001),
         Mth.ceil(box.maxY - 0.001) - 1,
         Mth.ceil(box.maxZ - 0.001)
      );
   }

   /** The old angle, whole turns away, so that it is less than half a turn from the new one. */
   private static float near(float old, float now) {
      while (now - old < -180.0F) {
         old -= 360.0F;
      }

      while (now - old >= 180.0F) {
         old += 360.0F;
      }

      return old;
   }
}
