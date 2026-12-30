package dev.uranium.client.view;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

public final class WaterEdge {
   static final double HIGH = 0.3;
   public static final float CLOSE = 0.002F;

   private WaterEdge() {
   }

   public static float nearest(float usual, Camera camera) {
      Level level = Minecraft.getInstance().level;
      if (level != null && camera.isInitialized() && RenderSystem.getDevice().getDeviceInfo().isZZeroToOne()) {
         double y = camera.position().y;
         BlockPos here = camera.blockPosition();
         return !isJustAbove(level, here, y) && !isJustAbove(level, here.below(), y) ? usual : 0.002F;
      } else {
         return usual;
      }
   }

   private static boolean isJustAbove(Level level, BlockPos pos, double y) {
      FluidState fluid = level.getFluidState(pos);
      return fluid.is(FluidTags.WATER) && isJustAbove(y - pos.getY() - fluid.getHeight(level, pos));
   }

   static boolean isJustAbove(double height) {
      return height > -0.3 && height < 0.3;
   }
}
