package dev.uranium.client.vertex;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.client.loader.ClientNeoforgeSpecific;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.BakedQuad.MaterialInfo;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class ItemFaces {
   private static final int MOST = 16;
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final Class<?> FIXED = List.of(1, 2, 3).getClass();
   private static final Class<?> SMALL_FIXED = List.of(1).getClass();
   private static final Map<List<BakedQuad>, ItemFaces> KNOWN = new MapMaker().weakKeys().makeMap();
   /** For faces that have more than a slice can hold. The game draws them. */
   private static final ItemFaces NOT_PLAIN = new ItemFaces(List.of());
   private final ItemFaces.Slice[] slices;

   private ItemFaces(List<BakedQuad> quads) {
      List<ItemFaces.Slice> slices = new ArrayList<>();
      int from = 0;

      for (int i = 1; i <= quads.size(); i++) {
         if (i == quads.size() || i - from == 16 || !drawnAlike(quads.get(from).materialInfo(), quads.get(i).materialInfo())) {
            slices.add(new ItemFaces.Slice(quads.subList(from, i)));
            from = i;
         }
      }

      this.slices = slices.toArray(new ItemFaces.Slice[0]);
   }

   private static boolean drawnAlike(MaterialInfo a, MaterialInfo b) {
      return a.itemRenderType() == b.itemRenderType() && a.itemGlintRenderType() == b.itemGlintRenderType();
   }

   public static @Nullable ItemFaces of(List<BakedQuad> quads) {
      if ((quads.getClass() == FIXED || quads.getClass() == SMALL_FIXED) && !quads.isEmpty()) {
         ItemFaces faces = KNOWN.get(quads);
         if (faces == null) {
            faces = quads.stream().allMatch(ClientNeoforgeSpecific::isPlain) ? new ItemFaces(quads) : NOT_PLAIN;
            KNOWN.put(quads, faces);
         }

         return faces != NOT_PLAIN ? faces : null;
      } else {
         return null;
      }
   }

   public ItemFaces.Slice[] slices() {
      return this.slices;
   }

   public static final class Slice implements LateShape {
      private final RenderType renderType;
      private final RenderType glintRenderType;
      private final int count;
      private final float[] positions;
      private final long[] uv;
      private final byte[] directions;
      private final int[] tints;
      private final int[] emissions;

      private Slice(List<BakedQuad> quads) {
         this.count = quads.size();
         this.renderType = quads.getFirst().materialInfo().itemRenderType();
         this.glintRenderType = quads.getFirst().materialInfo().itemGlintRenderType();
         this.positions = new float[this.count * 12];
         this.uv = new long[this.count * 4];
         this.directions = new byte[this.count];
         this.tints = new int[this.count];
         this.emissions = new int[this.count];

         for (int i = 0; i < this.count; i++) {
            BakedQuad quad = quads.get(i);

            for (int corner = 0; corner < 4; corner++) {
               Vector3fc position = quad.position(corner);
               this.positions[(i * 4 + corner) * 3] = position.x();
               this.positions[(i * 4 + corner) * 3 + 1] = position.y();
               this.positions[(i * 4 + corner) * 3 + 2] = position.z();
               this.uv[i * 4 + corner] = quad.packedUV(corner);
            }

            this.directions[i] = (byte)quad.direction().ordinal();
            this.tints[i] = quad.materialInfo().tintIndex();
            this.emissions[i] = quad.materialInfo().lightEmission();
         }
      }

      public RenderType renderType(boolean glint) {
         return glint ? this.glintRenderType : this.renderType;
      }

      public int faceCount() {
         return this.count;
      }

      @Override
      public int vertexCount() {
         return this.count * 4;
      }

      public void write(Pose pose, DirectVertices target, int[] tintLayers, int light, int overlay) {
         this.write(target.uranium$reserve(this.vertexCount()), pose, tintLayers, light, overlay, -1, CubeVertices.OF_RENDER_THREAD);
      }

      @Override
      public void write(long out, Pose pose, @Nullable Object extra, int light, int overlay, int color, CubeVertices.Scratch scratch) {
         int[] tintLayers = (int[])extra;
         Matrix4f matrix = pose.pose();
         Vector3f at = scratch.vector;
         int[] normals = scratch.normals;
         int known = 0;

         for (int face = 0; face < this.count; face++) {
            int direction = this.directions[face];
            if ((known >> direction & 1) == 0) {
               known |= 1 << direction;
               Vector3f normal = pose.transformNormal(ItemFaces.DIRECTIONS[direction].getUnitVec3f(), at);
               normals[direction] = DirectVertices.packNormal(normal.x, normal.y, normal.z);
            }

            int tint = this.tints[face];
            int abgr = ARGB.toABGR(tint >= 0 && tint < tintLayers.length ? tintLayers[tint] : color);
            long overlayAndLight = overlay & 4294967295L | (long)LightCoordsUtil.lightCoordsWithEmission(light, this.emissions[face]) << 32;
            int corner = face * 4;

            while (corner < face * 4 + 4) {
               matrix.transformPosition(this.positions[corner * 3], this.positions[corner * 3 + 1], this.positions[corner * 3 + 2], at);
               MemoryUtil.memPutFloat(out, at.x);
               MemoryUtil.memPutFloat(out + 4L, at.y);
               MemoryUtil.memPutFloat(out + 8L, at.z);
               MemoryUtil.memPutInt(out + 12L, abgr);
               MemoryUtil.memPutLong(out + 16L, this.uv[corner]);
               MemoryUtil.memPutLong(out + 24L, overlayAndLight);
               MemoryUtil.memPutInt(out + 32L, normals[direction]);
               corner++;
               out += 36L;
            }
         }
      }
   }
}
