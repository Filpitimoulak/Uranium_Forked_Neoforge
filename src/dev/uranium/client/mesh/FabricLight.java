package dev.uranium.client.mesh;

import net.minecraft.client.renderer.block.BlockModelLighter.AdjacencyInfo;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;

final class FabricLight {
   private static final int[] AHEAD = new int[6];
   private static final int[] BESIDE = new int[24];
   static final int[] CORNERS = new int[]{0, 1, 2, 3, 2, 3, 0, 1, 3, 0, 1, 2, 0, 1, 2, 3, 3, 0, 1, 2, 1, 2, 3, 0};
   private static final int BOTH = 16711935;
   int brightness;
   long coords;

   void flat(int light, float shade, int emission) {
      this.brightness = (ARGB.as8BitChannel(shade) & 0xFF) * 16843009;
      this.coords = pack(light, emission) * 281479271743489L;
   }

   private static long pack(int light, int emission) {
      if (emission == 15) {
         light = 15728880;
      } else if (emission != 0) {
         light = Math.max(light & 0xFF, emission << 4) | Math.max(light >> 16 & 0xFF, emission << 4) << 16;
      }

      return light & 0xFF | light >>> 8 & 0xFF00;
   }

   void smooth(MeshSnapshot around, int center, FabricShape shape, boolean outside, float shadeOfSide, int emission) {
      int side = shape.side.get3DDataValue();
      int ahead = AHEAD[side];
      int base = outside ? center + ahead : center;
      int beside2 = BESIDE[side * 4 + 2];
      int beside3 = BESIDE[side * 4 + 3];
      int cell0 = around.look(base + BESIDE[side * 4]);
      int cell1 = around.look(base + BESIDE[side * 4 + 1]);
      int cell2 = around.look(base + beside2);
      int cell3 = around.look(base + beside3);
      boolean open0 = around.letsLightThrough(cell0);
      boolean open1 = around.letsLightThrough(cell1);
      boolean open2 = around.letsLightThrough(cell2);
      boolean open3 = around.letsLightThrough(cell3);
      int cell02 = !open0 && !open2 ? cell0 : around.look(cell0 + beside2);
      int cell03 = !open0 && !open3 ? cell0 : around.look(cell0 + beside3);
      int cell12 = !open1 && !open2 ? cell1 : around.look(cell1 + beside2);
      int cell13 = !open1 && !open3 ? cell1 : around.look(cell1 + beside3);
      int middle = around.look(outside && !around.isSolidCell(center + ahead) ? center + ahead : center);
      int light1 = blend(around, cell3, cell0, cell03, middle);
      int light2 = blend(around, cell2, cell0, cell02, middle);
      int light3 = blend(around, cell2, cell1, cell12, middle);
      int light4 = blend(around, cell3, cell1, cell13, middle);
      float[] shade = around.shade;
      float shadeMiddle = shade[around.look(base)];
      float shade1 = (shade[cell3] + shade[cell0] + shade[cell03] + shadeMiddle) * 0.25F * shadeOfSide;
      float shade2 = (shade[cell2] + shade[cell0] + shade[cell02] + shadeMiddle) * 0.25F * shadeOfSide;
      float shade3 = (shade[cell2] + shade[cell1] + shade[cell12] + shadeMiddle) * 0.25F * shadeOfSide;
      float shade4 = (shade[cell3] + shade[cell1] + shade[cell13] + shadeMiddle) * 0.25F * shadeOfSide;
      this.brightness = 0;
      this.coords = 0L;
      int[] corners = shape.corners;
      if (corners != null) {
         this.set(corners[0], light1, shade1, emission);
         this.set(corners[1], light2, shade2, emission);
         this.set(corners[2], light3, shade3, emission);
         this.set(corners[3], light4, shade4, emission);
      } else {
         float[] weights = shape.weights;

         for (int corner = 0; corner < 4; corner++) {
            float weight1 = weights[corner * 4];
            float weight2 = weights[corner * 4 + 1];
            float weight3 = weights[corner * 4 + 2];
            float weight4 = weights[corner * 4 + 3];
            int sky = (int)((light1 >> 16) * weight1 + (light2 >> 16) * weight2 + (light3 >> 16) * weight3 + (light4 >> 16) * weight4) & 0xFF;
            int block = (int)((light1 & 0xFF) * weight1 + (light2 & 0xFF) * weight2 + (light3 & 0xFF) * weight3 + (light4 & 0xFF) * weight4) & 0xFF;
            this.set(corner, sky << 16 | block, shade1 * weight1 + shade2 * weight2 + shade3 * weight3 + shade4 * weight4, emission);
         }
      }
   }

   private void set(int corner, int light, float shade, int emission) {
      this.brightness = this.brightness | (ARGB.as8BitChannel(shade) & 0xFF) << corner * 8;
      this.coords = this.coords | pack(light, emission) << corner * 16;
   }

   private static int blend(MeshSnapshot around, int a, int b, int c, int middle) {
      int lowestBlock = 65536;
      int lowestSky = 65536;
      int[] coords = around.coords;
      int lightA = coords[a];
      int lightB = coords[b];
      int lightC = coords[c];
      int lightMiddle = coords[middle];
      if (around.letsLightThrough(a)) {
         lowestBlock = lightA & 65535;
         lowestSky = lightA >>> 16;
      }

      if (around.letsLightThrough(b)) {
         lowestBlock = Math.min(lowestBlock, lightB & 65535);
         lowestSky = Math.min(lowestSky, lightB >>> 16);
      }

      if (around.letsLightThrough(c)) {
         lowestBlock = Math.min(lowestBlock, lightC & 65535);
         lowestSky = Math.min(lowestSky, lightC >>> 16);
      }

      if (around.letsLightThrough(middle)) {
         lowestBlock = Math.min(lowestBlock, lightMiddle & 65535);
         lowestSky = Math.min(lowestSky, lightMiddle >>> 16);
      }

      lowestBlock &= 65535;
      lowestSky &= 65535;
      int block = Math.max(lightA & 65535, lowestBlock)
         + Math.max(lightB & 65535, lowestBlock)
         + Math.max(lightC & 65535, lowestBlock)
         + Math.max(lightMiddle & 65535, lowestBlock);
      int sky = Math.max(lightA >>> 16, lowestSky)
         + Math.max(lightB >>> 16, lowestSky)
         + Math.max(lightC >>> 16, lowestSky)
         + Math.max(lightMiddle >>> 16, lowestSky);
      return (sky << 16) + block >> 2 & 16711935;
   }

   static {
      for (Direction direction : Direction.values()) {
         int side = direction.get3DDataValue();
         AHEAD[side] = MeshSnapshot.step(direction);

         for (int i = 0; i < 4; i++) {
            BESIDE[side * 4 + i] = MeshSnapshot.step(AdjacencyInfo.fromFacing(direction).corners[i]);
         }
      }
   }
}
