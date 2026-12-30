package dev.uranium.client.mesh;

import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.renderer.block.BlockModelLighter.AdjacencyInfo;
import net.minecraft.client.renderer.block.BlockModelLighter.AmbientVertexRemap;
import net.minecraft.client.renderer.block.BlockModelLighter.SizeInfo;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;

final class SmoothLight {
   private static final int[] AHEAD = new int[6];
   private static final int[] BESIDE = new int[24];
   private static final int[] CORNERS = new int[24];
   private static final int[] WEIGHTS = new int[192];

   private SmoothLight() {
   }

   static void light(MeshSnapshot around, int center, Direction direction, QuadShape shape, boolean outside, QuadInstance out) {
      int side = direction.get3DDataValue();
      int ahead = AHEAD[side];
      int base = outside ? center + ahead : center;
      int beside2 = BESIDE[side * 4 + 2];
      int beside3 = BESIDE[side * 4 + 3];
      int cell0 = around.look(base + BESIDE[side * 4]);
      int cell1 = around.look(base + BESIDE[side * 4 + 1]);
      int cell2 = around.look(base + beside2);
      int cell3 = around.look(base + beside3);
      boolean open0 = around.letsLightThrough(cell0 + ahead);
      boolean open1 = around.letsLightThrough(cell1 + ahead);
      boolean open2 = around.letsLightThrough(cell2 + ahead);
      boolean open3 = around.letsLightThrough(cell3 + ahead);
      int cell02 = !open0 && !open2 ? cell0 : around.look(cell0 + beside2);
      int cell03 = !open0 && !open3 ? cell0 : around.look(cell0 + beside3);
      int cell12 = !open1 && !open2 ? cell0 : around.look(cell1 + beside2);
      int cell13 = !open1 && !open3 ? cell0 : around.look(cell1 + beside3);
      int[] coords = around.coords;
      int middle = !outside && around.isSolidCell(center + ahead) ? center : center + ahead;
      int lightMiddle = coords[around.look(middle)];
      int light1 = LightCoordsUtil.smoothBlend(coords[cell3], coords[cell0], coords[cell03], lightMiddle);
      int light2 = LightCoordsUtil.smoothBlend(coords[cell2], coords[cell0], coords[cell02], lightMiddle);
      int light3 = LightCoordsUtil.smoothBlend(coords[cell2], coords[cell1], coords[cell12], lightMiddle);
      int light4 = LightCoordsUtil.smoothBlend(coords[cell3], coords[cell1], coords[cell13], lightMiddle);
      float[] shade = around.shade;
      float shadeMiddle = shade[around.look(base)];
      float shade1 = (shade[cell3] + shade[cell0] + shade[cell03] + shadeMiddle) * 0.25F;
      float shade2 = (shade[cell2] + shade[cell0] + shade[cell02] + shadeMiddle) * 0.25F;
      float shade3 = (shade[cell2] + shade[cell1] + shade[cell12] + shadeMiddle) * 0.25F;
      float shade4 = (shade[cell3] + shade[cell1] + shade[cell13] + shadeMiddle) * 0.25F;
      if (!shape.partial) {
         set(out, CORNERS[side * 4], light1, shade1);
         set(out, CORNERS[side * 4 + 1], light2, shade2);
         set(out, CORNERS[side * 4 + 2], light3, shade3);
         set(out, CORNERS[side * 4 + 3], light4, shade4);
      } else {
         float[] sizes = shape.sizes;

         for (int corner = side * 4; corner < side * 4 + 4; corner++) {
            int from = corner * 8;
            float weight1 = sizes[WEIGHTS[from]] * sizes[WEIGHTS[from + 1]];
            float weight2 = sizes[WEIGHTS[from + 2]] * sizes[WEIGHTS[from + 3]];
            float weight3 = sizes[WEIGHTS[from + 4]] * sizes[WEIGHTS[from + 5]];
            float weight4 = sizes[WEIGHTS[from + 6]] * sizes[WEIGHTS[from + 7]];
            set(
               out,
               CORNERS[corner],
               LightCoordsUtil.smoothWeightedBlend(light1, light2, light3, light4, weight1, weight2, weight3, weight4),
               Math.clamp(shade1 * weight1 + shade2 * weight2 + shade3 * weight3 + shade4 * weight4, 0.0F, 1.0F)
            );
         }
      }
   }

   private static void set(QuadInstance out, int corner, int light, float shade) {
      out.setLightCoords(corner, light);
      out.setBrightness(corner, (short)ARGB.as8BitChannel(shade));
   }

   static {
      for (Direction direction : Direction.values()) {
         int side = direction.get3DDataValue();
         AdjacencyInfo info = AdjacencyInfo.fromFacing(direction);
         AHEAD[side] = MeshSnapshot.step(direction);

         for (int i = 0; i < 4; i++) {
            BESIDE[side * 4 + i] = MeshSnapshot.step(info.corners[i]);
         }

         AmbientVertexRemap corners = AmbientVertexRemap.fromFacing(direction);
         int[] order = new int[]{corners.vert0, corners.vert1, corners.vert2, corners.vert3};
         SizeInfo[][] weights = new SizeInfo[][]{info.vert0Weights, info.vert1Weights, info.vert2Weights, info.vert3Weights};

         for (int corner = 0; corner < 4; corner++) {
            CORNERS[side * 4 + corner] = order[corner];

            for (int i = 0; i < 8; i++) {
               WEIGHTS[(side * 4 + corner) * 8 + i] = weights[corner][i].index;
            }
         }
      }
   }
}
