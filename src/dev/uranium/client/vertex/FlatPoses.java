package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.Arrays;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.system.MemoryUtil;

/**
 * entities.flat_poses: the finished poses of the last frame in flat arrays, already as the card wants them. A part that is where it was, below a
 * parent that is where it was, isn't worked out again. If only its place is new, only the place is. The rest is the game's own maths, number by
 * number (JOML's translate, rotateAffine and scale), so every bit is the game's. The arithmetic of a mob's normals is the same as that of its
 * places as long as both began alike, then it is done once.
 *
 * What is kept is found by its number in the list, and only believed if the list was finished in the last frame and everything it came from has the same bits.
 */
final class FlatPoses {
   /** As written to the card: three rows of the matrix, three packed normals, one unused. */
   static final int WORDS = CardCorners.POSE_BYTES / 4;
   private static final int MOVES = 9;
   private static final int TURN = 7;
   /** What the render thread finds out while it adds a part: these are as in the last frame. */
   private static final int SAME_PLACE = 1;
   private static final int SAME_TURN = 2;
   private static final int SAME_PARENT = 4;
   private static final int ALL_SAME = SAME_PLACE | SAME_TURN | SAME_PARENT;
   /** What is known about a finished pose. */
   private static final int TURN_KEPT = 1;
   private static final int ALL_KEPT = 2;
   /** The root is no matrix we know the maths for. Such a mob goes through the game's own objects. */
   private static final int SLOW = 4;
   /** The normals' matrix has the same bits as that of the places. */
   private static final int ONE = 8;
   private static final int TRUSTED = 16;
   /** One of the game's own poses. Only then the normals lie in their array even if they are the same. */
   private static final int ROOT = 32;
   private static final int KEPT = TURN_KEPT | ALL_KEPT;
   int[] words = new int[0];
   private float[] normals = new float[0];
   private byte[] same = new byte[0];
   private byte[] known = new byte[0];
   /** So many poses of the last list were finished. */
   private int finished;
   private long nanos;

   void grow(int length) {
      if (this.same.length >= length) {
         return;
      }

      this.words = Arrays.copyOf(this.words, length * WORDS);
      this.normals = Arrays.copyOf(this.normals, length * 9);
      this.same = Arrays.copyOf(this.same, length);
      this.known = Arrays.copyOf(this.known, length);
   }

   /** The list was finished up to here, or 0: it was not. */
   void next(int finished) {
      this.finished = finished;
      this.nanos = 0L;
   }

   /** A guess of the work that waits. */
   long nanos() {
      return this.nanos;
   }

   private static int bits(float value) {
      return Float.floatToRawIntBits(value);
   }

   private static float number(int bits) {
      return Float.intBitsToFloat(bits);
   }

   /** One of the game's poses, finished at once. */
   void root(int at, Pose pose, CubeVertices.Scratch scratch) {
      Matrix4f m = pose.pose();
      int properties = m.properties();
      if ((properties & (Matrix4f.PROPERTY_IDENTITY | Matrix4f.PROPERTY_TRANSLATION)) != 0 || (properties & Matrix4f.PROPERTY_AFFINE) == 0) {
         this.known[at] = SLOW;
         return;
      }

      int[] words = this.words;
      float[] normals = this.normals;
      Matrix3f n = pose.normal();
      boolean trusted = (Object)pose instanceof CubeVertices.TrustedPose t && t.uranium$trustedNormals();
      int out = at * WORDS;
      int side = at * 9;
      int before = at < this.finished ? this.known[at] : SLOW;
      int m00 = bits(m.m00()), m10 = bits(m.m10()), m20 = bits(m.m20()), m30 = bits(m.m30());
      int m01 = bits(m.m01()), m11 = bits(m.m11()), m21 = bits(m.m21()), m31 = bits(m.m31());
      int m02 = bits(m.m02()), m12 = bits(m.m12()), m22 = bits(m.m22()), m32 = bits(m.m32());
      if ((before & (SLOW | ROOT)) == ROOT
         && (before & TRUSTED) != 0 == trusted
         && ((words[out] ^ m00) | (words[out + 1] ^ m10) | (words[out + 2] ^ m20)
            | (words[out + 4] ^ m01) | (words[out + 5] ^ m11) | (words[out + 6] ^ m21)
            | (words[out + 8] ^ m02) | (words[out + 9] ^ m12) | (words[out + 10] ^ m22)) == 0
         && ((bits(normals[side]) ^ bits(n.m00)) | (bits(normals[side + 1]) ^ bits(n.m01)) | (bits(normals[side + 2]) ^ bits(n.m02))
            | (bits(normals[side + 3]) ^ bits(n.m10)) | (bits(normals[side + 4]) ^ bits(n.m11)) | (bits(normals[side + 5]) ^ bits(n.m12))
            | (bits(normals[side + 6]) ^ bits(n.m20)) | (bits(normals[side + 7]) ^ bits(n.m21)) | (bits(normals[side + 8]) ^ bits(n.m22))) == 0) {
         boolean all = ((words[out + 3] ^ m30) | (words[out + 7] ^ m31) | (words[out + 11] ^ m32)) == 0;
         words[out + 3] = m30;
         words[out + 7] = m31;
         words[out + 11] = m32;
         this.known[at] = (byte)(before & ~KEPT | (all ? KEPT : TURN_KEPT));
         return;
      }

      words[out] = m00;
      words[out + 1] = m10;
      words[out + 2] = m20;
      words[out + 3] = m30;
      words[out + 4] = m01;
      words[out + 5] = m11;
      words[out + 6] = m21;
      words[out + 7] = m31;
      words[out + 8] = m02;
      words[out + 9] = m12;
      words[out + 10] = m22;
      words[out + 11] = m32;
      normals[side] = n.m00;
      normals[side + 1] = n.m01;
      normals[side + 2] = n.m02;
      normals[side + 3] = n.m10;
      normals[side + 4] = n.m11;
      normals[side + 5] = n.m12;
      normals[side + 6] = n.m20;
      normals[side + 7] = n.m21;
      normals[side + 8] = n.m22;
      boolean one = ((bits(n.m00) ^ m00) | (bits(n.m01) ^ m01) | (bits(n.m02) ^ m02)
         | (bits(n.m10) ^ m10) | (bits(n.m11) ^ m11) | (bits(n.m12) ^ m12)
         | (bits(n.m20) ^ m20) | (bits(n.m21) ^ m21) | (bits(n.m22) ^ m22)) == 0;
      this.pack(out, n.m00, n.m01, n.m02, n.m10, n.m11, n.m12, n.m20, n.m21, n.m22, trusted, scratch);
      this.known[at] = (byte)(ROOT | (one ? ONE : 0) | (trusted ? TRUSTED : 0));
   }

   /** All parts of a model, one after the other from first on. Their parents are counted from the model's own pose, which lies before first. */
   void parts(int first, ModelPart[] list, int[] above, int[] parents, float[] moves) {
      byte[] same = this.same;
      int finished = this.finished;
      int changed = 0;

      for (int i = 0; i < list.length; i++) {
         int at = first + i;
         int parent = first - 1 + above[i];
         int kept = look(list[i], moves, at * MOVES, parents[at] == parent ? SAME_PARENT : 0);
         parents[at] = parent;
         if (at >= finished) {
            kept = 0;
         }

         same[at] = (byte)kept;
         if (kept != ALL_SAME) {
            changed++;
         }
      }

      this.nanos += list.length * 4L + changed * 36L;
   }

   /** Writes down how the part lies in its parent, as far as that is new. */
   void part(int at, boolean sameParent, ModelPart part, float[] moves) {
      int same = look(part, moves, at * MOVES, sameParent ? SAME_PARENT : 0);
      if (at >= this.finished) {
         same = 0;
      }

      this.same[at] = (byte)same;
      this.nanos += same == ALL_SAME ? 4L : 40L;
   }

   private static int look(ModelPart part, float[] moves, int move, int same) {
      int x = bits(part.x), y = bits(part.y), z = bits(part.z);
      if (((bits(moves[move]) ^ x) | (bits(moves[move + 1]) ^ y) | (bits(moves[move + 2]) ^ z)) == 0) {
         same |= SAME_PLACE;
      } else {
         moves[move] = part.x;
         moves[move + 1] = part.y;
         moves[move + 2] = part.z;
      }

      if (((bits(moves[move + 3]) ^ bits(part.xRot)) | (bits(moves[move + 4]) ^ bits(part.yRot)) | (bits(moves[move + 5]) ^ bits(part.zRot))
         | (bits(moves[move + 6]) ^ bits(part.xScale)) | (bits(moves[move + 7]) ^ bits(part.yScale)) | (bits(moves[move + 8]) ^ bits(part.zScale))) == 0) {
         same |= SAME_TURN;
      } else {
         moves[move + 3] = part.xRot;
         moves[move + 4] = part.yRot;
         moves[move + 5] = part.zRot;
         moves[move + 6] = part.xScale;
         moves[move + 7] = part.yScale;
         moves[move + 8] = part.zScale;
      }

      return same;
   }

   /** Works out the poses from first to before end. A parent always lies before its parts and in the same piece. */
   void finish(int first, int end, Pose[] poses, int[] parents, float[] moves, float[] turns, CubeVertices.Scratch scratch) {
      byte[] known = this.known;
      byte[] same = this.same;

      for (int at = first; at < end; at++) {
         int parent = parents[at];
         if (parent < 0) {
            if (known[at] == SLOW) {
               this.take(at, poses[at], scratch);
            }

            continue;
         }

         int above = known[parent];
         if ((above & SLOW) != 0) {
            LateModels.finish(poses, parents, moves, turns, at, scratch.turn);
            this.take(at, poses[at], scratch);
            known[at] = SLOW;
            continue;
         }

         int own = same[at];
         int before = known[at];
         if (own == ALL_SAME && (above & TURN_KEPT) != 0 && (before & SLOW) == 0) {
            if ((above & ALL_KEPT) != 0) {
               known[at] = (byte)(before | KEPT);
            } else {
               this.place(at, parent, moves);
               known[at] = (byte)(before & ~KEPT | TURN_KEPT);
            }
         } else if ((own & (SAME_TURN | SAME_PARENT)) == (SAME_TURN | SAME_PARENT) && (above & TURN_KEPT) != 0 && (before & SLOW) == 0) {
            this.place(at, parent, moves);
            known[at] = (byte)(before & ~KEPT | TURN_KEPT);
         } else {
            this.place(at, parent, moves);
            known[at] = (byte)this.turn(at, parent, above, moves, turns, scratch);
         }
      }
   }

   private void take(int at, Pose pose, CubeVertices.Scratch scratch) {
      int[] words = this.words;
      int out = at * WORDS;
      Matrix4f m = pose.pose();
      words[out] = bits(m.m00());
      words[out + 1] = bits(m.m10());
      words[out + 2] = bits(m.m20());
      words[out + 3] = bits(m.m30());
      words[out + 4] = bits(m.m01());
      words[out + 5] = bits(m.m11());
      words[out + 6] = bits(m.m21());
      words[out + 7] = bits(m.m31());
      words[out + 8] = bits(m.m02());
      words[out + 9] = bits(m.m12());
      words[out + 10] = bits(m.m22());
      words[out + 11] = bits(m.m32());
      Matrix3f n = pose.normal();
      boolean trusted = (Object)pose instanceof CubeVertices.TrustedPose t && t.uranium$trustedNormals();
      this.pack(out, n.m00, n.m01, n.m02, n.m10, n.m11, n.m12, n.m20, n.m21, n.m22, trusted, scratch);
   }

   /** Matrix4f.translate. */
   private void place(int at, int parent, float[] moves) {
      int[] words = this.words;
      int in = parent * WORDS;
      int out = at * WORDS;
      int move = at * MOVES;
      float x = moves[move] / 16.0F;
      float y = moves[move + 1] / 16.0F;
      float z = moves[move + 2] / 16.0F;
      words[out + 3] = bits(moved(number(words[in]), number(words[in + 1]), number(words[in + 2]), number(words[in + 3]), x, y, z));
      words[out + 7] = bits(moved(number(words[in + 4]), number(words[in + 5]), number(words[in + 6]), number(words[in + 7]), x, y, z));
      words[out + 11] = bits(moved(number(words[in + 8]), number(words[in + 9]), number(words[in + 10]), number(words[in + 11]), x, y, z));
   }

   private static float moved(float byX, float byY, float byZ, float start, float x, float y, float z) {
      return org.joml.Math.fma(byX, x, org.joml.Math.fma(byY, y, org.joml.Math.fma(byZ, z, start)));
   }

   /** Matrix4f.rotateAffine and Matrix3f.rotate, which are the same sums, then Pose.scale. */
   private int turn(int at, int parent, int above, float[] moves, float[] turns, CubeVertices.Scratch scratch) {
      int[] words = this.words;
      float[] normals = this.normals;
      int in = parent * WORDS;
      int out = at * WORDS;
      int sideIn = parent * 9;
      int side = at * 9;
      int move = at * MOVES;
      float a00 = number(words[in]), a10 = number(words[in + 1]), a20 = number(words[in + 2]);
      float a01 = number(words[in + 4]), a11 = number(words[in + 5]), a21 = number(words[in + 6]);
      float a02 = number(words[in + 8]), a12 = number(words[in + 9]), a22 = number(words[in + 10]);
      boolean one = (above & ONE) != 0;
      float n00 = a00, n01 = a01, n02 = a02, n10 = a10, n11 = a11, n12 = a12, n20 = a20, n21 = a21, n22 = a22;
      if (!one) {
         n00 = normals[sideIn];
         n01 = normals[sideIn + 1];
         n02 = normals[sideIn + 2];
         n10 = normals[sideIn + 3];
         n11 = normals[sideIn + 4];
         n12 = normals[sideIn + 5];
         n20 = normals[sideIn + 6];
         n21 = normals[sideIn + 7];
         n22 = normals[sideIn + 8];
      }

      float turnX = moves[move + 3];
      float turnY = moves[move + 4];
      float turnZ = moves[move + 5];
      if (turnX != 0.0F || turnY != 0.0F || turnZ != 0.0F) {
         int kept = at * TURN;
         float qx;
         float qy;
         float qz;
         float qw;
         if (((bits(turns[kept]) ^ bits(turnX)) | (bits(turns[kept + 1]) ^ bits(turnY)) | (bits(turns[kept + 2]) ^ bits(turnZ))) == 0) {
            qx = turns[kept + 3];
            qy = turns[kept + 4];
            qz = turns[kept + 5];
            qw = turns[kept + 6];
         } else {
            Quaternionf turn = scratch.turn.rotationZYX(turnZ, turnY, turnX);
            qx = turn.x;
            qy = turn.y;
            qz = turn.z;
            qw = turn.w;
            turns[kept] = turnX;
            turns[kept + 1] = turnY;
            turns[kept + 2] = turnZ;
            turns[kept + 3] = qx;
            turns[kept + 4] = qy;
            turns[kept + 5] = qz;
            turns[kept + 6] = qw;
         }

         float ww = qw * qw, xx = qx * qx, yy = qy * qy, zz = qz * qz;
         float zw = qz * qw, dzw = zw + zw;
         float xy = qx * qy, dxy = xy + xy;
         float xz = qx * qz, dxz = xz + xz;
         float yw = qy * qw, dyw = yw + yw;
         float yz = qy * qz, dyz = yz + yz;
         float xw = qx * qw, dxw = xw + xw;
         float r00 = ww + xx - zz - yy;
         float r01 = dxy + dzw;
         float r02 = dxz - dyw;
         float r10 = dxy - dzw;
         float r11 = yy - zz + ww - xx;
         float r12 = dyz + dxw;
         float r20 = dyw + dxz;
         float r21 = dyz - dxw;
         float r22 = zz - yy - xx + ww;
         float b00 = a00 * r00 + a10 * r01 + a20 * r02;
         float b01 = a01 * r00 + a11 * r01 + a21 * r02;
         float b02 = a02 * r00 + a12 * r01 + a22 * r02;
         float b10 = a00 * r10 + a10 * r11 + a20 * r12;
         float b11 = a01 * r10 + a11 * r11 + a21 * r12;
         float b12 = a02 * r10 + a12 * r11 + a22 * r12;
         float b20 = a00 * r20 + a10 * r21 + a20 * r22;
         float b21 = a01 * r20 + a11 * r21 + a21 * r22;
         float b22 = a02 * r20 + a12 * r21 + a22 * r22;
         a00 = b00;
         a01 = b01;
         a02 = b02;
         a10 = b10;
         a11 = b11;
         a12 = b12;
         a20 = b20;
         a21 = b21;
         a22 = b22;
         if (one) {
            n00 = b00;
            n01 = b01;
            n02 = b02;
            n10 = b10;
            n11 = b11;
            n12 = b12;
            n20 = b20;
            n21 = b21;
            n22 = b22;
         } else {
            float c00 = n00 * r00 + n10 * r01 + n20 * r02;
            float c01 = n01 * r00 + n11 * r01 + n21 * r02;
            float c02 = n02 * r00 + n12 * r01 + n22 * r02;
            float c10 = n00 * r10 + n10 * r11 + n20 * r12;
            float c11 = n01 * r10 + n11 * r11 + n21 * r12;
            float c12 = n02 * r10 + n12 * r11 + n22 * r12;
            float c20 = n00 * r20 + n10 * r21 + n20 * r22;
            float c21 = n01 * r20 + n11 * r21 + n21 * r22;
            float c22 = n02 * r20 + n12 * r21 + n22 * r22;
            n00 = c00;
            n01 = c01;
            n02 = c02;
            n10 = c10;
            n11 = c11;
            n12 = c12;
            n20 = c20;
            n21 = c21;
            n22 = c22;
         }
      }

      boolean trusted = (above & TRUSTED) != 0;
      float scaleX = moves[move + 6];
      float scaleY = moves[move + 7];
      float scaleZ = moves[move + 8];
      if (scaleX != 1.0F || scaleY != 1.0F || scaleZ != 1.0F) {
         a00 *= scaleX;
         a01 *= scaleX;
         a02 *= scaleX;
         a10 *= scaleY;
         a11 *= scaleY;
         a12 *= scaleY;
         a20 *= scaleZ;
         a21 *= scaleZ;
         a22 *= scaleZ;
         one = false;
         float byX = 1.0F;
         float byY = 1.0F;
         float byZ = 1.0F;
         if (Math.abs(scaleX) == Math.abs(scaleY) && Math.abs(scaleY) == Math.abs(scaleZ)) {
            if (scaleX < 0.0F || scaleY < 0.0F || scaleZ < 0.0F) {
               byX = Math.signum(scaleX);
               byY = Math.signum(scaleY);
               byZ = Math.signum(scaleZ);
            }
         } else {
            byX = 1.0F / scaleX;
            byY = 1.0F / scaleY;
            byZ = 1.0F / scaleZ;
            trusted = false;
         }

         n00 *= byX;
         n01 *= byX;
         n02 *= byX;
         n10 *= byY;
         n11 *= byY;
         n12 *= byY;
         n20 *= byZ;
         n21 *= byZ;
         n22 *= byZ;
      }

      words[out] = bits(a00);
      words[out + 1] = bits(a10);
      words[out + 2] = bits(a20);
      words[out + 4] = bits(a01);
      words[out + 5] = bits(a11);
      words[out + 6] = bits(a21);
      words[out + 8] = bits(a02);
      words[out + 9] = bits(a12);
      words[out + 10] = bits(a22);
      if (!one) {
         normals[side] = n00;
         normals[side + 1] = n01;
         normals[side + 2] = n02;
         normals[side + 3] = n10;
         normals[side + 4] = n11;
         normals[side + 5] = n12;
         normals[side + 6] = n20;
         normals[side + 7] = n21;
         normals[side + 8] = n22;
      }

      this.pack(out, n00, n01, n02, n10, n11, n12, n20, n21, n22, trusted, scratch);
      return (one ? ONE : 0) | (trusted ? TRUSTED : 0);
   }

   private void pack(
      int out, float n00, float n01, float n02, float n10, float n11, float n12, float n20, float n21, float n22, boolean trusted, CubeVertices.Scratch scratch
   ) {
      int[] words = this.words;
      if (trusted) {
         words[out + 12] = DirectVertices.packNormal(n00, n01, n02);
         words[out + 13] = DirectVertices.packNormal(n10, n11, n12);
         words[out + 14] = DirectVertices.packNormal(n20, n21, n22);
      } else {
         Matrix3f n = scratch.normal.set(n00, n01, n02, n10, n11, n12, n20, n21, n22);
         words[out + 12] = CubeVertices.packNormal(n, 1.0F, 0.0F, 0.0F, scratch.vector);
         words[out + 13] = CubeVertices.packNormal(n, 0.0F, 1.0F, 0.0F, scratch.vector);
         words[out + 14] = CubeVertices.packNormal(n, 0.0F, 0.0F, 1.0F, scratch.vector);
      }
   }

   void send(int first, int end, long posesForCard) {
      MemoryUtil.memIntBuffer(posesForCard + (long)first * CardCorners.POSE_BYTES, (end - first) * WORDS).put(this.words, first * WORDS, (end - first) * WORDS);
   }
}
