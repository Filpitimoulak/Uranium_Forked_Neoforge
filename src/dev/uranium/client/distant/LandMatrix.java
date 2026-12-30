package dev.uranium.client.distant;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What distant_land.vsh works out the corners with, so that land_list.comp gets the very same numbers. */
record LandMatrix(
   Matrix4f matrix, int blockX, int blockY, int blockZ, float offsetX, float offsetY, float offsetZ, float wider, float clearWater
) {
   /** The camera as in the game's GlobalSettingsUniform. */
   static LandMatrix of(Matrix4f matrix, Vec3 camera, float wider, float clearWater) {
      int x = Mth.floor(camera.x);
      int y = Mth.floor(camera.y);
      int z = Mth.floor(camera.z);
      return new LandMatrix(matrix, x, y, z, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z), wider, clearWater);
   }
}
