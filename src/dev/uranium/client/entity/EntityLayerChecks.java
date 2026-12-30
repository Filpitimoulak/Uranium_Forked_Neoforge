package dev.uranium.client.entity;

import dev.uranium.compat.Additions;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.layers.BeeStingerLayer;
import net.minecraft.client.renderer.entity.layers.BlockDecorationLayer;
import net.minecraft.client.renderer.entity.layers.BreezeEyesLayer;
import net.minecraft.client.renderer.entity.layers.BreezeWindLayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.layers.CatCollarLayer;
import net.minecraft.client.renderer.entity.layers.CreeperPowerLayer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.Deadmau5EarsLayer;
import net.minecraft.client.renderer.entity.layers.DolphinCarryingItemLayer;
import net.minecraft.client.renderer.entity.layers.DrownedOuterLayer;
import net.minecraft.client.renderer.entity.layers.EnderEyesLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.FrostbiteOuterLayer;
import net.minecraft.client.renderer.entity.layers.HorseMarkingLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.layers.PandaHoldsItemLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.PhantomEyesLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.RopesLayer;
import net.minecraft.client.renderer.entity.layers.SheepWoolLayer;
import net.minecraft.client.renderer.entity.layers.SheepWoolUndercoatLayer;
import net.minecraft.client.renderer.entity.layers.SimpleEquipmentLayer;
import net.minecraft.client.renderer.entity.layers.SkeletonClothingLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.client.renderer.entity.layers.SpinAttackEffectLayer;
import net.minecraft.client.renderer.entity.layers.SulfurCubeInnerLayer;
import net.minecraft.client.renderer.entity.layers.TropicalFishPatternLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.layers.WitherArmorLayer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.layers.WolfCollarLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class EntityLayerChecks {
   private static final Set<Class<?>> POSE_FREE = Set.of(
      BlockDecorationLayer.class,
      BreezeEyesLayer.class,
      BreezeWindLayer.class,
      CapeLayer.class,
      CarriedBlockLayer.class,
      CatCollarLayer.class,
      CreeperPowerLayer.class,
      Deadmau5EarsLayer.class,
      DolphinCarryingItemLayer.class,
      DrownedOuterLayer.class,
      EnderEyesLayer.class,
      EyesLayer.class,
      FrostbiteOuterLayer.class,
      HorseMarkingLayer.class,
      HumanoidArmorLayer.class,
      IronGolemCrackinessLayer.class,
      LivingEntityEmissiveLayer.class,
      LlamaDecorLayer.class,
      PandaHoldsItemLayer.class,
      ParrotOnShoulderLayer.class,
      PhantomEyesLayer.class,
      RopesLayer.class,
      SheepWoolLayer.class,
      SheepWoolUndercoatLayer.class,
      SimpleEquipmentLayer.class,
      SkeletonClothingLayer.class,
      SlimeOuterLayer.class,
      SpiderEyesLayer.class,
      SpinAttackEffectLayer.class,
      SulfurCubeInnerLayer.class,
      TropicalFishPatternLayer.class,
      VillagerProfessionLayer.class,
      WingsLayer.class,
      WitherArmorLayer.class,
      WolfArmorLayer.class,
      WolfCollarLayer.class
   );
   public static final int POSE_NEVER = 0;
   public static final int POSE_ALWAYS = 1;
   public static final int POSE_CHECK_STATE = 2;
   /** As above, and armor that another mod draws needs the pose too. */
   public static final int POSE_CHECK_ARMOR = 3;
   /**
    * Fabric API's own: the one for capes only asks whether there is one. The one for armor gives the parent model to mods that draw a piece themselves (ArmorRenderer),
    * so whoever wears such a piece gets the pose.
    */
   private static final Set<String> FABRIC = Set.of(
      "net.fabricmc.fabric.mixin.client.rendering.CapeLayerMixin", "net.fabricmc.fabric.mixin.client.rendering.HumanoidArmorLayerMixin"
   );
   /** Another mod changed this layer or one it is made from, so nobody knows whether it reads the pose. */
   private static final ClassValue<Boolean> CHANGED = new ClassValue<>() {
      @Override
      protected Boolean computeValue(Class<?> kind) {
         for (Class<?> type = kind; type != null && type != Object.class; type = type.getSuperclass()) {
            if (Additions.byOthers(type, FABRIC)) {
               return true;
            }
         }

         return false;
      }
   };

   private EntityLayerChecks() {
   }

   public static int classify(List<? extends RenderLayer<?, ?>> layers) {
      int mode = 0;
      int i = 0;

      for (int size = layers.size(); i < size; i++) {
         Class<?> kind = layers.get(i).getClass();
         if (CHANGED.get(kind)) {
            return 1;
         }

         if (kind == HumanoidArmorLayer.class && Additions.byOthers(kind)) {
            mode = 3;
         }

         if (!POSE_FREE.contains(kind)) {
            if (kind != ItemInHandLayer.class
               && kind != PlayerItemInHandLayer.class
               && kind != CustomHeadLayer.class
               && kind != CrossedArmsItemLayer.class
               && kind != ArrowLayer.class
               && kind != BeeStingerLayer.class) {
               return 1;
            }

            mode = Math.max(mode, 2);
         }
      }

      return mode;
   }

   public static boolean needsParentPose(List<? extends RenderLayer<?, ?>> layers, LivingEntityRenderState state) {
      int i = 0;

      for (int size = layers.size(); i < size; i++) {
         if (needsParentPose((RenderLayer<?, ?>)layers.get(i), state)) {
            return true;
         }
      }

      return false;
   }

   public static boolean needsPose(int mode, LivingEntityRenderState state) {
      return mode == 1 || mode >= 2 && stateNeedsParentPose(state) || mode == 3 && wearsForeignArmor(state);
   }

   /**
    * Fabric API's answer to which item has an ArmorRenderer, one look into a map. It makes them anew with every reload of the resources, so nothing is kept here.
    * Null if it can't be asked: then every piece of armor counts.
    */
   private static final @Nullable MethodHandle ARMOR_RENDERER = findArmorRenderers();

   private static @Nullable MethodHandle findArmorRenderers() {
      try {
         Class<?> registry = Class.forName("net.fabricmc.fabric.impl.client.rendering.ArmorRendererRegistryImpl");
         Class<?> renderer = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer");
         return MethodHandles.publicLookup().findStatic(registry, "get", MethodType.methodType(renderer, Item.class)).asType(MethodType.methodType(Object.class, Item.class));
      } catch (ReflectiveOperationException | LinkageError e) {
         return null;
      }
   }

   private static boolean wearsForeignArmor(LivingEntityRenderState state) {
      return !(state instanceof HumanoidRenderState human)
         || isForeign(human.headEquipment)
         || isForeign(human.chestEquipment)
         || isForeign(human.legsEquipment)
         || isForeign(human.feetEquipment);
   }

   private static boolean isForeign(ItemStack piece) {
      if (piece.isEmpty()) {
         return false;
      }

      if (ARMOR_RENDERER == null) {
         return true;
      }

      try {
         return (Object)ARMOR_RENDERER.invokeExact(piece.getItem()) != null;
      } catch (Throwable e) {
         return true;
      }
   }

   public static boolean stateNeedsParentPose(LivingEntityRenderState state) {
      if (state.headItem.isEmpty() && state.wornHeadType == null) {
         if (state instanceof ArmedEntityRenderState armed && (!armed.rightHandItemState.isEmpty() || !armed.leftHandItemState.isEmpty())) {
            return true;
         } else {
            return state instanceof HoldingEntityRenderState holding && !holding.heldItem.isEmpty()
                  || state instanceof CopperGolemRenderState golem && !golem.blockOnAntenna.isEmpty()
               ? true
               : state instanceof AvatarRenderState avatar && (avatar.arrowCount > 0 || avatar.stingerCount > 0);
         }
      } else {
         return true;
      }
   }

   static boolean needsParentPose(RenderLayer<?, ?> layer, LivingEntityRenderState state) {
      Class<?> kind = layer.getClass();
      if (POSE_FREE.contains(kind)) {
         return false;
      }

      if (kind != ItemInHandLayer.class && kind != PlayerItemInHandLayer.class) {
         if (kind == CustomHeadLayer.class) {
            return !state.headItem.isEmpty() || state.wornHeadType != null;
         } else if (kind == CrossedArmsItemLayer.class) {
            return !(state instanceof HoldingEntityRenderState holding && holding.heldItem.isEmpty());
         } else if (kind == ArrowLayer.class) {
            return !(state instanceof AvatarRenderState avatar && avatar.arrowCount <= 0);
         } else {
            return kind != BeeStingerLayer.class ? true : !(state instanceof AvatarRenderState avatar && avatar.stingerCount <= 0);
         }
      } else {
         return !(state instanceof ArmedEntityRenderState armed && armed.rightHandItemState.isEmpty() && armed.leftHandItemState.isEmpty());
      }
   }
}
