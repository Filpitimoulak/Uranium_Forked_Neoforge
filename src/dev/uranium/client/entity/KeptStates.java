package dev.uranium.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.RabbitRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.renderstate.RenderStateExtensions;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/**
 * Between two ticks the world stands still: nothing about a mob changes until the next tick, packet or task. Only the point in time between the ticks and the camera move on.
 * So what the game reads from a mob in every frame is read once, and the frames after that only work out again what follows from those two.
 * Only for animals whose renderers are known line by line. Everything else goes the game's way.
 */
public final class KeptStates {
   /** Counts everything that may change the world. Only the render thread writes and reads it. */
   private static int moment;

   private KeptStates() {
   }

   public static void somethingHappened() {
      moment++;
   }

   private static boolean isKnown(Class<?> kind) {
      return kind == Cow.class || kind == Pig.class || kind == Sheep.class || kind == Chicken.class || kind == Rabbit.class;
   }

   /** Names, leashes, riders, dying mobs and things on the head depend on more than the time and the camera's place. */
   private static boolean canKeep(LivingEntity mob, EntityRenderState state, EntityRenderer<?, ?> renderer) {
      return isKnown(mob.getClass())
         && renderer.getClass().getName().startsWith("net.minecraft.") // another mod may have registered its own
         && state.getClass().getName().startsWith("net.minecraft.")
         && state instanceof LivingEntityRenderState living
         && !mob.hasCustomName()
         && !mob.isCustomNameVisible()
         && state.nameTag == null
         && state.scoreText == null
         && state.leashStates == null
         && !mob.isPassenger()
         && mob.isAlive()
         && mob.deathTime == 0
         && living.bedOrientation == null
         && mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
   }

   public static void keep(Entity entity, EntityRenderState state, EntityRenderDispatcher dispatcher, Vec3 camera) {
      if (entity instanceof LivingEntity mob) {
         Holder holder = (Holder)mob;
         Kept kept = holder.uranium$kept();
         EntityRenderer<?, ?> renderer = dispatcher.getRenderer(mob);
         if (canKeep(mob, state, renderer)) {
            if (kept == null) {
               kept = new Kept();
               holder.uranium$keep(kept);
            }

            kept.state = (LivingEntityRenderState)state;
            kept.renderer = renderer;
            kept.moment = moment;
            kept.camera = camera;
            kept.shadows = Minecraft.getInstance().options.entityShadows().get();
         } else if (kept != null) {
            holder.uranium$keep(null);
         }
      }
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   public static @Nullable EntityRenderState take(Entity entity, float partialTicks, EntityRenderDispatcher dispatcher, Vec3 camera) {
      if (!(entity instanceof LivingEntity mob)) {
         return null;
      }

      Kept kept = ((Holder)mob).uranium$kept();
      if (kept == null || kept.moment != moment || kept.shadows != Minecraft.getInstance().options.entityShadows().get()) {
         return null;
      }

      EntityRenderer renderer = kept.renderer;
      if (renderer != dispatcher.getRenderer(mob)) {
         return null;
      }

      LivingEntityRenderState state = kept.state;
      if (state.nameTag != null || state.scoreText != null || state.leashStates != null) {
         return null; // another mod has put it there
      }

      // NeoForge asks other mods in every frame whether a name is shown. One that wants a name here gets the game's own way.
      RenderNameTagEvent.CanRender asked = new RenderNameTagEvent.CanRender(mob, state, mob.getDisplayName(), renderer, partialTicks);
      NeoForge.EVENT_BUS.post(asked);
      if (asked.canRender().isTrue()) {
         return null;
      }
      state.partialTick = partialTicks; // NeoForge keeps it in the state and hands it to other mods
      state.ageInTicks = mob.tickCount + partialTicks;
      turn(mob, state, partialTicks);
      if (state instanceof ChickenRenderState chicken) {
         Chicken from = (Chicken)mob;
         chicken.flap = Mth.lerp(partialTicks, from.oFlap, from.flap);
         chicken.flapSpeed = Mth.lerp(partialTicks, from.oFlapSpeed, from.flapSpeed);
      } else if (state instanceof SheepRenderState sheep) {
         Sheep from = (Sheep)mob;
         sheep.headEatAngleScale = from.getHeadEatAngleScale(partialTicks);
         sheep.headEatPositionScale = from.getHeadEatPositionScale(partialTicks);
      } else if (state instanceof RabbitRenderState rabbit) {
         rabbit.jumpCompletion = ((Rabbit)mob).getJumpCompletion(partialTicks);
      }

      boolean moves = mob.xOld != mob.getX() || mob.yOld != mob.getY() || mob.zOld != mob.getZ() || mob.xo != mob.getX() || mob.yo != mob.getY() || mob.zo != mob.getZ();
      if (moves) {
         state.x = Mth.lerp(partialTicks, mob.xOld, mob.getX());
         state.y = Mth.lerp(partialTicks, mob.yOld, mob.getY());
         state.z = Mth.lerp(partialTicks, mob.zOld, mob.getZ());
         state.lightCoords = renderer.getPackedLightCoords(mob, partialTicks);
      }

      if (moves || !camera.equals(kept.camera)) {
         kept.camera = camera;
         state.distanceToCameraSq = dispatcher.distanceToSqr(mob);
         renderer.extractShadow(state, Minecraft.getInstance(), mob.level());
      }

      // What other mods add to a state through NeoForge, they add in every frame, also to one that is used again.
      RenderStateExtensions.onUpdateEntityRenderState(renderer, mob, state);
      return state;
   }

   private static void turn(LivingEntity mob, LivingEntityRenderState state, float partialTicks) {
      float head = Mth.rotLerp(partialTicks, mob.yHeadRotO, mob.yHeadRot);
      state.bodyRot = Mth.rotLerp(partialTicks, mob.yBodyRotO, mob.yBodyRot);
      state.yRot = Mth.wrapDegrees(head - state.bodyRot);
      state.xRot = mob.getXRot(partialTicks);
      state.walkAnimationPos = mob.walkAnimation.position(partialTicks);
      state.walkAnimationSpeed = mob.walkAnimation.speed(partialTicks);
      state.wornHeadAnimationPos = state.walkAnimationPos;
      state.ticksSinceKineticHitFeedback = mob.getTicksSinceLastKineticHitFeedback(partialTicks);
   }

   public static final class Kept {
      private LivingEntityRenderState state;
      private EntityRenderer<?, ?> renderer;
      private Vec3 camera;
      private int moment;
      private boolean shadows;
   }

   public interface Holder {
      @Nullable Kept uranium$kept();

      void uranium$keep(@Nullable Kept kept);
   }
}
