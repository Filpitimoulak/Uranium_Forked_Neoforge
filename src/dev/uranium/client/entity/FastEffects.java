package dev.uranium.client.entity;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.client.vertex.DirectVertices;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

public final class FastEffects {
   private static final int VERTEX_SIZE = DefaultVertexFormat.ENTITY.getVertexSize();
   private static final int FLAME_OVERLAY = OverlayTexture.pack(0, 10);
   private static final int SHADOW_LIGHT = 15728880;
   private static final int SHADOW_NORMAL = DirectVertices.packNormal(0.0F, 1.0F, 0.0F);
   private static final long SHADOW_OVERLAY_AND_LIGHT = OverlayTexture.NO_OVERLAY & 4294967295L | 67555025202708480L;
   private static final Vector3f SCRATCH = new Vector3f();

   private FastEffects() {
   }

   public static void writeFlame(
      Pose pose, EntityRenderState state, Quaternionfc rotation, DirectVertices target, TextureAtlasSprite fire1, TextureAtlasSprite fire2
   ) {
      float s = state.boundingBoxWidth * 1.4F;
      pose.scale(s, s, s);
      float h = state.boundingBoxHeight / s;
      pose.rotate(rotation);
      pose.translate(0.0F, 0.0F, 0.3F - (int)h * 0.02F);
      int quads = 0;

      for (float rem = h; rem > 0.0F; rem -= 0.45F) {
         quads++;
      }

      if (quads != 0) {
         int lightCoords = LightCoordsUtil.withBlock(state.lightCoords, 15);
         long overlayAndLight = FLAME_OVERLAY & 4294967295L | (long)lightCoords << 32;
         Vector3f normalVec = pose.transformNormal(0.0F, 1.0F, 0.0F, SCRATCH);
         int normal = DirectVertices.packNormal(normalVec.x, normalVec.y, normalVec.z);
         Matrix4f matrix = pose.pose();
         long out = target.uranium$reserve(quads * 4);
         float r = 0.5F;
         float yo = 0.0F;
         float zo = 0.0F;

         for (int ss = 0; ss < quads; ss++) {
            TextureAtlasSprite tex = (ss & 1) == 0 ? fire1 : fire2;
            float u0 = tex.getU0();
            float v0 = tex.getV0();
            float u1 = tex.getU1();
            float v1 = tex.getV1();
            if ((ss / 2 & 1) == 0) {
               float tmp = u1;
               u1 = u0;
               u0 = tmp;
            }

            float yBottom = -yo;
            float yTop = 1.4F - yo;
            putEntityVertex(out, matrix, -r, yBottom, zo, -1, u1, v1, overlayAndLight, normal);
            out += VERTEX_SIZE;
            putEntityVertex(out, matrix, r, yBottom, zo, -1, u0, v1, overlayAndLight, normal);
            out += VERTEX_SIZE;
            putEntityVertex(out, matrix, r, yTop, zo, -1, u0, v0, overlayAndLight, normal);
            out += VERTEX_SIZE;
            putEntityVertex(out, matrix, -r, yTop, zo, -1, u1, v0, overlayAndLight, normal);
            out += VERTEX_SIZE;
            yo -= 0.45F;
            r *= 0.9F;
            zo -= 0.03F;
         }
      }
   }

   public static void writeShadow(Matrix4fc pose, float radius, List<ShadowPiece> pieces, DirectVertices target) {
      int count = pieces.size();
      if (count != 0) {
         long out = target.uranium$reserve(count * 4);
         VoxelShape fullCube = Shapes.block();

         for (int i = 0; i < count; i++) {
            ShadowPiece piece = pieces.get(i);
            VoxelShape shape = piece.shapeBelow();
            float minX;
            float minY;
            float minZ;
            float maxX;
            float maxZ;
            if (shape == fullCube) {
               minX = 0.0F;
               minY = 0.0F;
               minZ = 0.0F;
               maxX = 1.0F;
               float maxY = 1.0F;
               maxZ = 1.0F;
            } else {
               AABB aabb = shape.bounds();
               minX = (float)aabb.minX;
               minY = (float)aabb.minY;
               minZ = (float)aabb.minZ;
               maxX = (float)aabb.maxX;
               float maxY = (float)aabb.maxY;
               maxZ = (float)aabb.maxZ;
            }

            float x01 = piece.relativeX() + minX;
            float x11 = piece.relativeX() + maxX;
            float y01 = piece.relativeY() + minY;
            float z01 = piece.relativeZ() + minZ;
            float z11 = piece.relativeZ() + maxZ;
            float u0 = -x01 / 2.0F / radius + 0.5F;
            float u1 = -x11 / 2.0F / radius + 0.5F;
            float v0 = -z01 / 2.0F / radius + 0.5F;
            float v1 = -z11 / 2.0F / radius + 0.5F;
            int abgr = ARGB.toABGR(ARGB.white(piece.alpha()));
            putEntityVertex(out, pose, x01, y01, z01, abgr, u0, v0, SHADOW_OVERLAY_AND_LIGHT, SHADOW_NORMAL);
            out += VERTEX_SIZE;
            putEntityVertex(out, pose, x01, y01, z11, abgr, u0, v1, SHADOW_OVERLAY_AND_LIGHT, SHADOW_NORMAL);
            out += VERTEX_SIZE;
            putEntityVertex(out, pose, x11, y01, z11, abgr, u1, v1, SHADOW_OVERLAY_AND_LIGHT, SHADOW_NORMAL);
            out += VERTEX_SIZE;
            putEntityVertex(out, pose, x11, y01, z01, abgr, u1, v0, SHADOW_OVERLAY_AND_LIGHT, SHADOW_NORMAL);
            out += VERTEX_SIZE;
         }
      }
   }

   private static void putEntityVertex(long out, Matrix4fc matrix, float x, float y, float z, int abgr, float u, float v, long overlayAndLight, int normal) {
      Vector3f pos = matrix.transformPosition(x, y, z, SCRATCH);
      MemoryUtil.memPutFloat(out, pos.x);
      MemoryUtil.memPutFloat(out + 4L, pos.y);
      MemoryUtil.memPutFloat(out + 8L, pos.z);
      MemoryUtil.memPutInt(out + 12L, abgr);
      MemoryUtil.memPutFloat(out + 16L, u);
      MemoryUtil.memPutFloat(out + 20L, v);
      MemoryUtil.memPutLong(out + 24L, overlayAndLight);
      MemoryUtil.memPutInt(out + 32L, normal);
   }
}
