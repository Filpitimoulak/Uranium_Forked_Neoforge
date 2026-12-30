package dev.uranium.client.sky;

import dev.uranium.Uranium;
import dev.uranium.client.developer.Testing;
import dev.uranium.mixin.UraniumMixinPlugin;
import dev.uranium.module.Choices;
import java.io.IOException;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;

public final class Fog {
   private static final String NAME = "fog";
   private static final String BOSS = "boss_fog";
   private static final float NEVER = 1.0E9F;
   private static final Choices CHOICES = UraniumMixinPlugin.states().choices();
   private static boolean on = "false".equals(System.getProperty("uranium.enabled")) || CHOICES.get("fog", true);
   private static boolean boss = "false".equals(System.getProperty("uranium.enabled")) || CHOICES.get(BOSS, true);

   private Fog() {
   }

   public static boolean isOn() {
      return on;
   }

   public static boolean isShown() {
      return on && !Testing.isSkyLoud();
   }

   public static void turn(boolean on) {
      Fog.on = on;

      try {
         CHOICES.set("fog", on, true);
      } catch (IOException e) {
         Uranium.LOGGER.error("Could not save the choice for fog", e);
      }
   }

   public static boolean isBossOn() {
      return boss;
   }

   /** Whether a boss may bring its thick fog. Everything asks here, the game too, so that sky and distant land come back together with the view. */
   public static boolean isBossShown() {
      return boss && isShown();
   }

   public static void turnBoss(boolean on) {
      boss = on;

      try {
         CHOICES.set(BOSS, on, true);
      } catch (IOException e) {
         Uranium.LOGGER.error("Could not save the choice for the fog of bosses", e);
      }
   }

   public static boolean isOnlyHaze(Camera camera) {
      return camera.getFogType() == FogType.NONE
         && !(camera.entity() instanceof LivingEntity entity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS)));
   }

   public static void clear(FogData fog) {
      fog.environmentalStart = 1.0E9F;
      fog.environmentalEnd = 2.0E9F;
      fog.renderDistanceStart = 1.0E9F;
      fog.renderDistanceEnd = 2.0E9F;
   }
}
