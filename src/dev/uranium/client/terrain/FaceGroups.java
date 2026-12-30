package dev.uranium.client.terrain;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.util.Arrays;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class FaceGroups {
   private static final int SOUTH = 0;
   private static final int EAST = 1;
   private static final int UP = 2;
   private static final int ANY = 3;
   private static final int WEST = 4;
   private static final int NORTH = 5;
   private static final int DOWN = 6;
   public static final int COUNT = 7;
   private static final float FLAT = 1.0E-5F;
   private static final float REACH = 1.0F;
   private static final double FIRST = -2.5;
   private static final double LAST = 19.6;
   private static final int LEAST = 32;
   private static final long MODEL_FACE_NUMBER = 20L;
   private static final byte[][] STRETCHES = new byte[128][];
   private static final ThreadLocal<NativeScratch> SCRATCH = ThreadLocal.withInitial(NativeScratch::new);
   static final int STEPS = 6;

   private FaceGroups() {
   }

   public static int @Nullable [] sort(ByteBufferBuilder buffer, int count, int faceSize, int modelFaceSize) {
      if (count < 32) {
         return null;
      }

      long faces = buffer.pointer + buffer.nextResultOffset;
      long modelFaces = faces + (long)count * faceSize;
      byte[] groupOfModelFace = new byte[(int)((buffer.pointer + buffer.writeOffset - modelFaces) / modelFaceSize)];

      for (int i = 0; i < groupOfModelFace.length; i++) {
         groupOfModelFace[i] = (byte)groupOf(modelFaces + (long)i * modelFaceSize, modelFaceSize / 4);
      }

      return sort(faces, count, faceSize, groupOfModelFace);
   }

   private static int[] sort(long faces, int count, int faceSize, byte[] groupOfModelFace) {
      int[] starts = new int[8];

      for (int i = 0; i < count; i++) {
         starts[group(faces + (long)i * faceSize, groupOfModelFace) + 1]++;
      }

      for (int i = 1; i <= 7; i++) {
         starts[i] += starts[i - 1];
      }

      long bytes = (long)count * faceSize;
      long sorted = SCRATCH.get().ensure(bytes);
      int[] next = (int[])starts.clone();

      for (int i = 0; i < count; i++) {
         long face = faces + (long)i * faceSize;
         MemoryUtil.memCopy(face, sorted + (long)(next[group(face, groupOfModelFace)]++) * faceSize, faceSize);
      }

      MemoryUtil.memCopy(sorted, faces, bytes);
      return starts;
   }

   private static int group(long face, byte[] groupOfModelFace) {
      int number = MemoryUtil.memGetInt(face + 20L);
      return number >= 0 && number < groupOfModelFace.length ? groupOfModelFace[number] : 3;
   }

   static int groupOf(long modelFace, int cornerSize) {
      float ax = MemoryUtil.memGetFloat(modelFace);
      float ay = MemoryUtil.memGetFloat(modelFace + 4L);
      float az = MemoryUtil.memGetFloat(modelFace + 8L);
      long b = modelFace + cornerSize;
      float bx = MemoryUtil.memGetFloat(b);
      float by = MemoryUtil.memGetFloat(b + 4L);
      float bz = MemoryUtil.memGetFloat(b + 8L);
      long c = b + cornerSize;
      float cx = MemoryUtil.memGetFloat(c);
      float cy = MemoryUtil.memGetFloat(c + 4L);
      float cz = MemoryUtil.memGetFloat(c + 8L);
      long d = c + cornerSize;
      float dx = MemoryUtil.memGetFloat(d);
      float dy = MemoryUtil.memGetFloat(d + 4L);
      float dz = MemoryUtil.memGetFloat(d + 8L);
      if (isFlat(ax, bx, cx, dx)) {
         return pick(turn(ay, az, by, bz, cy, cz, dy, dz), 1, 4);
      } else if (isFlat(ay, by, cy, dy)) {
         return pick(turn(az, ax, bz, bx, cz, cx, dz, dx), 2, 6);
      } else {
         return isFlat(az, bz, cz, dz) ? pick(turn(ax, ay, bx, by, cx, cy, dx, dy), 0, 5) : 3;
      }
   }

   private static boolean isFlat(float a, float b, float c, float d) {
      float min = Math.min(Math.min(a, b), Math.min(c, d));
      float max = Math.max(Math.max(a, b), Math.max(c, d));
      return max - min <= 1.0E-5F && min >= -1.0F && max <= 2.0F;
   }

   private static int turn(float au, float av, float bu, float bv, float cu, float cv, float du, float dv) {
      float first = (bu - au) * (cv - av) - (bv - av) * (cu - au);
      float second = (du - cu) * (av - cv) - (dv - cv) * (au - cu);
      if (first >= 0.0F && second >= 0.0F && first + second > 0.0F) {
         return 1;
      } else {
         return first <= 0.0F && second <= 0.0F && first + second < 0.0F ? -1 : 0;
      }
   }

   private static int pick(int turn, int positive, int negative) {
      return turn > 0 ? positive : (turn < 0 ? negative : 3);
   }

   static int seenFrom(double x, double y, double z) {
      return 8 | (x >= -2.5 ? 2 : 0) | (x < 19.6 ? 16 : 0) | (y >= -2.5 ? 4 : 0) | (y < 19.6 ? 64 : 0) | (z >= -2.5 ? 1 : 0) | (z < 19.6 ? 32 : 0);
   }

   static void steps(Vec3 camera, int[] steps) {
      steps[0] = Mth.floor((camera.x - -2.5) / 16.0);
      steps[1] = Mth.floor((camera.x - 19.6) / 16.0);
      steps[2] = Mth.floor((camera.y - -2.5) / 16.0);
      steps[3] = Mth.floor((camera.y - 19.6) / 16.0);
      steps[4] = Mth.floor((camera.z - -2.5) / 16.0);
      steps[5] = Mth.floor((camera.z - 19.6) / 16.0);
   }

   static byte[] stretches(int groups) {
      return STRETCHES[groups];
   }

   static {
      for (int groups = 0; groups < STRETCHES.length; groups++) {
         byte[] stretches = new byte[8];
         int size = 0;

         for (int group = 0; group < 7; group++) {
            if ((groups >> group & 1) != 0) {
               if (size != 0 && stretches[size - 1] == group) {
                  stretches[size - 1]++;
               } else {
                  stretches[size++] = (byte)group;
                  stretches[size++] = (byte)(group + 1);
               }
            }
         }

         STRETCHES[groups] = Arrays.copyOf(stretches, size);
      }
   }

   public interface OfMesh {
      int @Nullable [] uranium$groups();

      void uranium$setGroups(int @Nullable [] var1);
   }

   public interface OfSection {
      int @Nullable [] uranium$groups(ChunkSectionLayer var1);
   }
}
