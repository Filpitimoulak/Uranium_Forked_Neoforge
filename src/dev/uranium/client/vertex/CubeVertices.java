package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.compat.OwnVersion;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.model.geom.ModelPart.Polygon;
import net.minecraft.client.model.geom.ModelPart.Vertex;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.util.ARGB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class CubeVertices implements LateShape {
   static final CubeVertices.Scratch OF_RENDER_THREAD = new CubeVertices.Scratch();
   private static final OwnVersion DRAWS_ITSELF = new OwnVersion(Cube.class, "compile", Pose.class, VertexConsumer.class, int.class, int.class, int.class);
   private final Polygon[] source;
   private final float[] corners;
   private final int cornerCount;
   private final int[] cornerOfVertex;
   private final boolean isBox;
   private final long[] uvBits;
   private final float[] uv;
   private final int[] axes;
   private final int[] vertexCounts;
   private final int vertexCount;
   /** For CardCorners: whether it was asked for this shape before, and where the shape lies in which of its tables. */
   boolean seenForCard;
   int tableOfCard;
   int placeOnCard;

   private CubeVertices(Polygon[] polygons) {
      this.source = (Polygon[])polygons.clone();
      this.vertexCounts = new int[polygons.length];
      int total = 0;

      for (int i = 0; i < polygons.length; i++) {
         this.vertexCounts[i] = polygons[i].vertices().length;
         total += this.vertexCounts[i];
      }

      this.vertexCount = total;
      this.cornerOfVertex = new int[total];
      this.uv = new float[total * 2];
      float[] found = new float[total * 3];
      int foundCount = 0;
      int next = 0;

      for (Polygon polygon : polygons) {
         for (Vertex vertex : polygon.vertices()) {
            float x = vertex.worldX();
            float y = vertex.worldY();
            float z = vertex.worldZ();
            int corner = 0;

            while (corner < foundCount && (found[corner * 3] != x || found[corner * 3 + 1] != y || found[corner * 3 + 2] != z)) {
               corner++;
            }

            if (corner == foundCount) {
               found[corner * 3] = x;
               found[corner * 3 + 1] = y;
               found[corner * 3 + 2] = z;
               foundCount++;
            }

            this.cornerOfVertex[next] = corner * 3;
            this.uv[next * 2] = vertex.u();
            this.uv[next * 2 + 1] = vertex.v();
            next++;
         }
      }

      this.uvBits = new long[total];

      for (int i = 0; i < total; i++) {
         this.uvBits[i] = Float.floatToRawIntBits(this.uv[i * 2]) & 4294967295L | (long)Float.floatToRawIntBits(this.uv[i * 2 + 1]) << 32;
      }

      this.axes = new int[polygons.length];

      for (int i = 0; i < polygons.length; i++) {
         this.axes[i] = axisOf(polygons[i].normal());
      }

      float[] box = asBox(found, foundCount);
      this.isBox = box != null;
      this.cornerCount = box != null ? 8 : foundCount;
      if (box == null) {
         this.corners = Arrays.copyOf(found, foundCount * 3);
      } else {
         this.corners = box;

         for (int i = 0; i < total; i++) {
            int corner = this.cornerOfVertex[i];
            int x = found[corner] == box[0] ? 0 : 1;
            int y = found[corner + 1] == box[2] ? 0 : 1;
            int z = found[corner + 2] == box[4] ? 0 : 1;
            this.cornerOfVertex[i] = (z * 4 + y * 2 + x) * 3;
         }
      }
   }

   public static boolean haveAll(List<Cube> boxes) {
      for (int i = 0; i < boxes.size(); i++) {
         Class<?> kind = boxes.get(i).getClass();
         if (!CubeVertices.Holder.class.isAssignableFrom(kind) || kind != Cube.class && DRAWS_ITSELF.get(kind)) {
            return false;
         }
      }

      return !boxes.isEmpty();
   }

   private static int axisOf(Vector3fc normal) {
      float[] parts = new float[]{normal.x(), normal.y(), normal.z()};
      int axis = 0;

      for (int i = 0; i < 3; i++) {
         if (parts[i] != 0.0F) {
            if (axis != 0 || Math.abs(parts[i]) != 1.0F) {
               return 0;
            }

            axis = parts[i] > 0.0F ? i + 1 : -i - 1;
         }
      }

      return axis;
   }

   private static float @Nullable [] asBox(float[] found, int count) {
      float[] box = new float[6];

      for (int axis = 0; axis < 3; axis++) {
         int kinds = 0;

         for (int i = 0; i < count; i++) {
            float value = found[i * 3 + axis];
            if ((kinds < 1 || box[axis * 2] != value) && (kinds < 2 || box[axis * 2 + 1] != value)) {
               if (kinds == 2) {
                  return null;
               }

               box[axis * 2 + kinds++] = value;
            }
         }

         if (kinds == 1) {
            box[axis * 2 + 1] = box[axis * 2];
         }
      }

      return box;
   }

   private static void moveBox(Matrix4f matrix, float[] box, float[] at) {
      moveAxis(matrix.m00(), matrix.m10(), matrix.m20(), matrix.m30(), box, at, 0);
      moveAxis(matrix.m01(), matrix.m11(), matrix.m21(), matrix.m31(), box, at, 1);
      moveAxis(matrix.m02(), matrix.m12(), matrix.m22(), matrix.m32(), box, at, 2);
   }

   private static void moveAxis(float byX, float byY, float byZ, float start, float[] box, float[] at, int out) {
      float z0 = org.joml.Math.fma(byZ, box[4], start);
      float z1 = org.joml.Math.fma(byZ, box[5], start);
      float y0z0 = org.joml.Math.fma(byY, box[2], z0);
      float y1z0 = org.joml.Math.fma(byY, box[3], z0);
      float y0z1 = org.joml.Math.fma(byY, box[2], z1);
      float y1z1 = org.joml.Math.fma(byY, box[3], z1);
      at[out] = org.joml.Math.fma(byX, box[0], y0z0);
      at[out + 3] = org.joml.Math.fma(byX, box[1], y0z0);
      at[out + 6] = org.joml.Math.fma(byX, box[0], y1z0);
      at[out + 9] = org.joml.Math.fma(byX, box[1], y1z0);
      at[out + 12] = org.joml.Math.fma(byX, box[0], y0z1);
      at[out + 15] = org.joml.Math.fma(byX, box[1], y0z1);
      at[out + 18] = org.joml.Math.fma(byX, box[0], y1z1);
      at[out + 21] = org.joml.Math.fma(byX, box[1], y1z1);
   }

   public static CubeVertices of(@Nullable CubeVertices current, Polygon[] polygons) {
      if (current != null && current.source.length == polygons.length) {
         int i = 0;

         while (true) {
            if (i == polygons.length) {
               return current;
            }

            if (current.source[i] != polygons[i]) {
               break;
            }

            i++;
         }
      }

      return new CubeVertices(polygons);
   }

   public void write(Pose pose, DirectVertices target, @Nullable UvMapping mapping, int light, int overlay, int color) {
      if (this.vertexCount > 0) {
         this.write(target.uranium$reserve(this.vertexCount), pose, mapping, light, overlay, color, OF_RENDER_THREAD);
      }
   }

   @Override
   public void write(long out, Pose pose, @Nullable Object extra, int light, int overlay, int color, CubeVertices.Scratch scratch) {
      UvMapping mapping = (UvMapping)extra;
      if (scratch.moved.length < this.cornerCount * 3) {
         scratch.moved = new float[this.cornerCount * 3];
      }

      float[] at = scratch.moved;
      Matrix4f matrix = pose.pose();
      if (this.isBox && (matrix.properties() & 12) == 0) {
         moveBox(matrix, this.corners, at);
      } else {
         this.moveEach(matrix, at, scratch.vector);
      }

      int normalX;
      int normalY;
      int normalZ;
      if ((Object)pose instanceof CubeVertices.TrustedPose trusted && trusted.uranium$trustedNormals()) {
         Matrix3f n = pose.normal();
         normalX = DirectVertices.packNormal(n.m00, n.m01, n.m02);
         normalY = DirectVertices.packNormal(n.m10, n.m11, n.m12);
         normalZ = DirectVertices.packNormal(n.m20, n.m21, n.m22);
      } else {
         normalX = packNormal(pose, 1.0F, 0.0F, 0.0F, scratch.vector);
         normalY = packNormal(pose, 0.0F, 1.0F, 0.0F, scratch.vector);
         normalZ = packNormal(pose, 0.0F, 0.0F, 1.0F, scratch.vector);
      }

      int abgr = ARGB.toABGR(color);
      long overlayAndLight = overlay & 4294967295L | (long)light << 32;
      int[] cornerOfVertex = this.cornerOfVertex;
      long[] uvBits = this.uvBits;
      int vertex = 0;
      if (mapping == null) {
         for (int face = 0; face < this.axes.length; face++) {
            int normal = switch (this.axes[face]) {
               case -3 -> opposite(normalZ);
               case -2 -> opposite(normalY);
               case -1 -> opposite(normalX);
               default -> {
                  Vector3fc direction = this.source[face].normal();
                  yield packNormal(pose, direction.x(), direction.y(), direction.z(), scratch.vector);
               }
               case 1 -> normalX;
               case 2 -> normalY;
               case 3 -> normalZ;
            };
            int end = vertex + this.vertexCounts[face];

            while (vertex < end) {
               int corner = cornerOfVertex[vertex];
               MemoryUtil.memPutFloat(out, at[corner]);
               MemoryUtil.memPutFloat(out + 4L, at[corner + 1]);
               MemoryUtil.memPutFloat(out + 8L, at[corner + 2]);
               MemoryUtil.memPutInt(out + 12L, abgr);
               MemoryUtil.memPutLong(out + 16L, uvBits[vertex]);
               MemoryUtil.memPutLong(out + 24L, overlayAndLight);
               MemoryUtil.memPutInt(out + 32L, normal);
               vertex++;
               out += 36L;
            }
         }
      } else {
         for (int face = 0; face < this.axes.length; face++) {
            int normal = switch (this.axes[face]) {
               case -3 -> opposite(normalZ);
               case -2 -> opposite(normalY);
               case -1 -> opposite(normalX);
               default -> {
                  Vector3fc direction = this.source[face].normal();
                  yield packNormal(pose, direction.x(), direction.y(), direction.z(), scratch.vector);
               }
               case 1 -> normalX;
               case 2 -> normalY;
               case 3 -> normalZ;
            };
            int end = vertex + this.vertexCounts[face];

            while (vertex < end) {
               int corner = cornerOfVertex[vertex];
               MemoryUtil.memPutFloat(out, at[corner]);
               MemoryUtil.memPutFloat(out + 4L, at[corner + 1]);
               MemoryUtil.memPutFloat(out + 8L, at[corner + 2]);
               MemoryUtil.memPutInt(out + 12L, abgr);
               MemoryUtil.memPutFloat(out + 16L, mapping.getU(this.uv[vertex * 2]));
               MemoryUtil.memPutFloat(out + 20L, mapping.getV(this.uv[vertex * 2 + 1]));
               MemoryUtil.memPutLong(out + 24L, overlayAndLight);
               MemoryUtil.memPutInt(out + 32L, normal);
               vertex++;
               out += 36L;
            }
         }
      }
   }

   /** The card only knows the three axes. */
   boolean fitsCard() {
      for (int axis : this.axes) {
         if (axis == 0) {
            return false;
         }
      }

      return this.vertexCount > 0;
   }

   int wordsOnCard() {
      return 1 + this.vertexCount * 6;
   }

   /** How many corners, then place, texture place and side of each. Sides: x, -x, y, -y, z, -z. */
   void writeForCard(long out) {
      MemoryUtil.memPutInt(out, this.vertexCount);
      out += 4L;
      int vertex = 0;

      for (int face = 0; face < this.axes.length; face++) {
         int axis = this.axes[face];
         int side = (Math.abs(axis) - 1) * 2 + (axis < 0 ? 1 : 0);

         for (int end = vertex + this.vertexCounts[face]; vertex < end; vertex++) {
            int corner = this.cornerOfVertex[vertex];
            int i = corner / 3;
            MemoryUtil.memPutFloat(out, this.isBox ? this.corners[i & 1] : this.corners[corner]);
            MemoryUtil.memPutFloat(out + 4L, this.isBox ? this.corners[2 + (i >> 1 & 1)] : this.corners[corner + 1]);
            MemoryUtil.memPutFloat(out + 8L, this.isBox ? this.corners[4 + (i >> 2)] : this.corners[corner + 2]);
            MemoryUtil.memPutLong(out + 12L, this.uvBits[vertex]);
            MemoryUtil.memPutInt(out + 20L, side);
            out += 24L;
         }
      }
   }

   /** The rows of the matrix, then the packed normals of the three axes. */
   static void writePose(long out, Pose pose, Vector3f scratch) {
      Matrix4f m = pose.pose();
      MemoryUtil.memPutFloat(out, m.m00());
      MemoryUtil.memPutFloat(out + 4L, m.m10());
      MemoryUtil.memPutFloat(out + 8L, m.m20());
      MemoryUtil.memPutFloat(out + 12L, m.m30());
      MemoryUtil.memPutFloat(out + 16L, m.m01());
      MemoryUtil.memPutFloat(out + 20L, m.m11());
      MemoryUtil.memPutFloat(out + 24L, m.m21());
      MemoryUtil.memPutFloat(out + 28L, m.m31());
      MemoryUtil.memPutFloat(out + 32L, m.m02());
      MemoryUtil.memPutFloat(out + 36L, m.m12());
      MemoryUtil.memPutFloat(out + 40L, m.m22());
      MemoryUtil.memPutFloat(out + 44L, m.m32());
      if ((Object)pose instanceof CubeVertices.TrustedPose trusted && trusted.uranium$trustedNormals()) {
         Matrix3f n = pose.normal();
         MemoryUtil.memPutInt(out + 48L, DirectVertices.packNormal(n.m00, n.m01, n.m02));
         MemoryUtil.memPutInt(out + 52L, DirectVertices.packNormal(n.m10, n.m11, n.m12));
         MemoryUtil.memPutInt(out + 56L, DirectVertices.packNormal(n.m20, n.m21, n.m22));
      } else {
         MemoryUtil.memPutInt(out + 48L, packNormal(pose, 1.0F, 0.0F, 0.0F, scratch));
         MemoryUtil.memPutInt(out + 52L, packNormal(pose, 0.0F, 1.0F, 0.0F, scratch));
         MemoryUtil.memPutInt(out + 56L, packNormal(pose, 0.0F, 0.0F, 1.0F, scratch));
      }
   }

   @Override
   public int vertexCount() {
      return this.vertexCount;
   }

   private void moveEach(Matrix4f matrix, float[] at, Vector3f scratch) {
      float[] corners = this.corners;

      for (int i = 0; i < this.cornerCount * 3; i += 3) {
         Vector3f position = this.isBox
            ? matrix.transformPosition(corners[i / 3 & 1], corners[2 + (i / 6 & 1)], corners[4 + i / 12], scratch)
            : matrix.transformPosition(corners[i], corners[i + 1], corners[i + 2], scratch);
         at[i] = position.x;
         at[i + 1] = position.y;
         at[i + 2] = position.z;
      }
   }

   private static int packNormal(Pose pose, float x, float y, float z, Vector3f scratch) {
      Vector3f normal = pose.transformNormal(x, y, z, scratch);
      return DirectVertices.packNormal(normal.x, normal.y, normal.z);
   }

   /** Of a pose whose normals aren't trusted. */
   static int packNormal(Matrix3f normals, float x, float y, float z, Vector3f scratch) {
      Vector3f normal = normals.transform(x, y, z, scratch).normalize();
      return DirectVertices.packNormal(normal.x, normal.y, normal.z);
   }

   private static int opposite(int normal) {
      return -((byte)normal) & 0xFF | (-((byte)(normal >> 8)) & 0xFF) << 8 | (-((byte)(normal >> 16)) & 0xFF) << 16;
   }

   public interface Holder {
      CubeVertices uranium$vertices();
   }

   public static final class Scratch {
      final Vector3f vector = new Vector3f();
      final Quaternionf turn = new Quaternionf();
      final Matrix3f normal = new Matrix3f();
      final int[] normals = new int[6];
      private float[] moved = new float[24];
   }

   public interface TrustedPose {
      boolean uranium$trustedNormals();
   }
}
