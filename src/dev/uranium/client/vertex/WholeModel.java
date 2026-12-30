package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import org.jspecify.annotations.Nullable;

/**
 * entities.whole_models: a model's parts and boxes in one flat list, so that a mob is one entry in LateModels and not one for each box, and nobody
 * walks through the tree of its parts for every mob. The list is compared with the tree once for each upload. Only on the render thread.
 */
public final class WholeModel {
   private static final int MOST_PARTS = 64;
   /** So many kinds of hidden parts of the same model are kept. With more it goes the old way. */
   private static final int MOST_LOOKS = 16;
   private static boolean on = dev.uranium.mixin.UraniumMixinPlugin.states().isOn("entities.whole_models");
   /** From the root on, each part before those in it, also empty ones. */
   private final ModelPart[] parts;
   private final int[] parents;
   /** The first part that is no longer inside this one. */
   private final int[] ends;
   private final CubeVertices[][] boxes;
   private final Look[] looks = new Look[MOST_LOOKS];
   private int lookCount;
   private @Nullable Look last;
   private boolean usable = true;
   private long checked;

   private WholeModel(int count) {
      this.parts = new ModelPart[count];
      this.parents = new int[count];
      this.ends = new int[count];
      this.boxes = new CubeVertices[count][];
   }

   /** Only between two frames. */
   public static void use(boolean now) {
      on = now;
   }

   static boolean isOn() {
      return on;
   }

   /** The boxes of the model as it is to be drawn now. Null: something about it is unusual, then it goes part by part. */
   static @Nullable Look of(ModelPart root, long upload) {
      LateParts.Part holder = (LateParts.Part)(Object)root;
      WholeModel model = holder.uranium$whole();
      if (model == null || model.checked != upload) {
         model = check(model, root);
         model.checked = upload;
         holder.uranium$setWhole(model);
      }

      return model.usable ? model.look() : null;
   }

   private static WholeModel check(@Nullable WholeModel model, ModelPart root) {
      if (model != null && model.usable && model.compare(root, 0) == model.parts.length) {
         return model;
      }

      int count = count(root, 0);
      WholeModel made = new WholeModel(count < 0 ? 0 : count);
      if (count < 0) {
         made.usable = false;
      } else {
         made.fill(root, -1, 0);
      }

      return made;
   }

   /** How many parts up to and with this one, -1 if one can't be drawn this way. */
   private static int count(ModelPart part, int before) {
      LateParts.Part inside = (LateParts.Part)(Object)part;
      if (part.getClass() != ModelPart.class || before >= MOST_PARTS) {
         return -1;
      }

      if (!inside.uranium$cubes().isEmpty()) {
         CubeVertices[] boxes = inside.uranium$cubeVertices();
         if (boxes == null) {
            return -1;
         }

         for (CubeVertices box : boxes) {
            if (box.vertexCount() > 0 && !box.fitsCard()) {
               return -1;
            }
         }
      }

      int count = before + 1;

      for (ModelPart child : inside.uranium$childArray()) {
         count = count(child, count);
         if (count < 0) {
            return -1;
         }
      }

      return count;
   }

   private static final CubeVertices[] NONE = new CubeVertices[0];

   private int fill(ModelPart part, int parent, int at) {
      LateParts.Part inside = (LateParts.Part)(Object)part;
      this.parts[at] = part;
      this.parents[at] = parent;
      // a copy: the part changes its own array in place
      this.boxes[at] = inside.uranium$cubes().isEmpty() ? NONE : inside.uranium$cubeVertices().clone();
      int next = at + 1;

      for (ModelPart child : inside.uranium$childArray()) {
         next = this.fill(child, at, next);
      }

      this.ends[at] = next;
      return next;
   }

   /** The number behind the last part in this one, -1 if anything is different. */
   private int compare(ModelPart part, int at) {
      if (at >= this.parts.length || this.parts[at] != part) {
         return -1;
      }

      LateParts.Part inside = (LateParts.Part)(Object)part;
      List<Cube> cubes = inside.uranium$cubes();
      CubeVertices[] known = this.boxes[at];
      if (cubes.isEmpty()) {
         if (known.length != 0) {
            return -1;
         }
      } else {
         CubeVertices[] now = inside.uranium$cubeVertices();
         if (now == null || now.length != known.length) {
            return -1;
         }

         for (int i = 0; i < known.length; i++) {
            if (now[i] != known[i]) {
               return -1;
            }
         }
      }

      int next = at + 1;

      for (ModelPart child : inside.uranium$childArray()) {
         next = this.compare(child, next);
         if (next < 0) {
            return -1;
         }
      }

      return next == this.ends[at] ? next : -1;
   }

   private @Nullable Look look() {
      ModelPart[] parts = this.parts;
      int[] ends = this.ends;
      long seen = 0L;
      long empty = 0L;

      for (int i = 0; i < parts.length;) {
         ModelPart part = parts[i];
         if (!part.visible) {
            i = ends[i];
         } else {
            seen |= 1L << i;
            if (part.skipDraw) {
               empty |= 1L << i;
            }

            i++;
         }
      }

      Look last = this.last;
      if (last != null && last.seen == seen && last.empty == empty) {
         return last;
      }

      for (int i = 0; i < this.lookCount; i++) {
         Look look = this.looks[i];
         if (look.seen == seen && look.empty == empty) {
            this.last = look;
            return look;
         }
      }

      if (this.lookCount == MOST_LOOKS) {
         return null;
      }

      Look look = new Look(this, seen, empty);
      this.looks[this.lookCount++] = look;
      this.last = look;
      return look;
   }

   /** The model with some of its parts hidden. Its poses: first the one it is drawn with, then one for each part. */
   static final class Look implements LateShape {
      private final long seen;
      private final long empty;
      final ModelPart[] parts;
      /** For each part the number of the pose it hangs on. */
      final int[] parents;
      final CubeVertices[] boxes;
      final int[] poses;
      /** Where each box begins, in bytes. */
      final int[] starts;
      private final int vertexCount;
      final int mostCorners;
      /** For CardCorners: where the boxes lie in which of its tables. */
      final int[] places;
      int tableOfCard;

      private Look(WholeModel model, long seen, long empty) {
         this.seen = seen;
         this.empty = empty;
         int most = Long.bitCount(seen);
         ModelPart[] parts = new ModelPart[most];
         int[] parents = new int[most];
         int[] poseOf = new int[model.parts.length];
         int partCount = 0;
         int boxCount = 0;

         for (CubeVertices[] boxes : model.boxes) {
            boxCount += boxes.length;
         }

         CubeVertices[] boxes = new CubeVertices[boxCount];
         int[] poses = new int[boxCount];
         int[] starts = new int[boxCount];
         int count = 0;
         int vertices = 0;
         int mostCorners = 0;

         for (int i = 0; i < model.parts.length; i++) {
            // what lies in a hidden part isn't in seen either, and a part with nothing in it needs no pose
            if ((seen >>> i & 1L) == 0L || model.boxes[i].length == 0 && model.ends[i] == i + 1) {
               continue;
            }

            parts[partCount] = model.parts[i];
            parents[partCount] = model.parents[i] < 0 ? 0 : poseOf[model.parents[i]];
            poseOf[i] = ++partCount;
            if ((empty >>> i & 1L) == 0L) {
               for (CubeVertices box : model.boxes[i]) {
                  if (box.vertexCount() > 0) {
                     boxes[count] = box;
                     poses[count] = partCount;
                     starts[count++] = vertices * VERTEX_SIZE;
                     vertices += box.vertexCount();
                     mostCorners = Math.max(mostCorners, box.vertexCount());
                  }
               }
            }
         }

         this.parts = Arrays.copyOf(parts, partCount);
         this.parents = Arrays.copyOf(parents, partCount);
         this.boxes = Arrays.copyOf(boxes, count);
         this.poses = Arrays.copyOf(poses, count);
         this.starts = Arrays.copyOf(starts, count);
         this.places = new int[count];
         this.vertexCount = vertices;
         this.mostCorners = mostCorners;
      }

      @Override
      public int vertexCount() {
         return this.vertexCount;
      }

      /** Its boxes have a pose each, so LateModels writes them one by one. */
      @Override
      public void write(long out, Pose pose, @Nullable Object extra, int light, int overlay, int color, CubeVertices.Scratch scratch) {
         throw new IllegalStateException();
      }
   }
}
