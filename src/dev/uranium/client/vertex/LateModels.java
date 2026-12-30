package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.client.thread.Helpers;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.renderer.texture.UvMapping;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class LateModels implements Helpers.Work {
   private static final int PIECE = 48;
   private static final int NANOS = 120;
   private static final int NANOS_PER_POSE = 60;
   private static final int MOVES = 9;
   private static final int TURN = 7;
   private static final int NANOS_PER_POSE_FOR_CARD = 80;
   /** Before so many pieces are complete no helper is woken. */
   private static final int EARLY_FROM = 3;
   private static boolean keptTurns = UraniumMixinPlugin.states().isOn("entities.kept_turns");
   private static boolean earlyPoses = UraniumMixinPlugin.states().isOn("entities.early_poses");
   private static boolean flatPoses = UraniumMixinPlugin.states().isOn("entities.flat_poses");
   private final ByteBufferBuilder memory;
   private final CubeVertices.Scratch[] scratch = new CubeVertices.Scratch[Helpers.WORKERS];
   private Pose[] poses = new Pose[0];
   private int[] parents = new int[0];
   private float[] moves = new float[0];
   /** entities.kept_turns: for each pose the three angles of the last frame and the quaternion that came out. New ones are all 0, which is never asked for. */
   private float[] turns = new float[0];
   /** entities.flat_poses, else empty. */
   private final FlatPoses flat = new FlatPoses();
   /** This list was put together for it, and the card takes nearly all boxes. */
   private boolean flatNow;
   private int poseCount;
   private int unfinished;
   private int[] pieces = new int[64];
   private int pieceCount;
   private final LateParts parts = new LateParts(this);
   private LateShape[] shapes = new LateShape[256];
   private @Nullable Object[] extras = new Object[256];
   private int[] details = new int[1024];
   private long[] offsets = new long[256];
   private long[] targets = new long[256];
   private int count;
   /** A whole model is one entry with many boxes. */
   private int boxCount;
   private int boxesAtPiece;
   /** Counts the lists ever begun. */
   private static long uploads = 1L;
   /** The boxes in the order of their places in the vertex buffer. */
   private int[] order = new int[0];
   private int ordered;
   /** Where the vertex buffer's bytes are being put together, 0 if the card must not help. */
   private long start;
   private int size;
   private long posesForCard;
   private CardCorners.@Nullable Batch batch;
   /** entities.early_poses: the helpers at work, and whether this upload is done with asking for them. */
   private @Nullable EarlyPoses early;
   private boolean noMoreEarly;
   /** The poses before this one are worked out. */
   private int posesDone;
   /** Where the helpers put them for the card, 0 if nowhere. */
   private long earlyForCard;
   /** What the last large upload had, with some room. */
   private int posesBefore;
   private int boxesBefore;

   public LateModels(ByteBufferBuilder memory) {
      this.memory = memory;
      Arrays.setAll(this.scratch, i -> new CubeVertices.Scratch());
   }

   /** These two only between two frames, see Turns. What a pose keeps is asked for by its angles, so it stays right however old it is. */
   public static void useKeptTurns(boolean on) {
      keptTurns = on;
   }

   public static void useEarlyPoses(boolean on) {
      earlyPoses = on;
   }

   /** Only between two frames. What was kept is thrown away. */
   public static void useFlatPoses(boolean on) {
      flatPoses = on;
   }

   public boolean isEmpty() {
      return this.count == 0;
   }

   public void add(List<Cube> cubes, Pose pose, DirectVertices target, @Nullable UvMapping mapping, int light, int overlay, int color) {
      this.addPose(pose);
      this.addBoxes(cubes, target, mapping, light, overlay, color);
   }

   void addBoxes(List<Cube> cubes, DirectVertices target, @Nullable UvMapping mapping, int light, int overlay, int color) {
      for (int i = 0; i < cubes.size(); i++) {
         CubeVertices box = ((CubeVertices.Holder)cubes.get(i)).uranium$vertices();
         if (box.vertexCount() != 0) {
            this.add(box, target, mapping, light, overlay, color, this.poseCount - 1);
         }
      }
   }

   void addBoxes(CubeVertices[] boxes, int totalVertices, DirectVertices target, UvMapping mapping, int light, int overlay, int color) {
      if (totalVertices != 0) {
         long pointer = target.uranium$reserve(totalVertices) - this.memory.pointer;
         int poseIndex = this.poseCount - 1;
         int needed = this.count + boxes.length;
         if (needed > this.shapes.length) {
            int size = this.shapes.length;

            while (size < needed) {
               size *= 2;
            }

            this.shapes = Arrays.copyOf(this.shapes, size);
            this.extras = Arrays.copyOf(this.extras, size);
            this.details = Arrays.copyOf(this.details, size * 4);
            this.offsets = Arrays.copyOf(this.offsets, size);
            this.targets = Arrays.copyOf(this.targets, size);
         }

         LateShape[] shapes = this.shapes;
         Object[] extras = this.extras;
         int[] details = this.details;
         long[] offsets = this.offsets;
         long[] targets = this.targets;
         int at = this.count;

         for (int i = 0; i < boxes.length; i++) {
            CubeVertices box = boxes[i];
            int vertices = box.vertexCount();
            if (vertices != 0) {
               shapes[at] = box;
               extras[at] = mapping;
               int detail = at * 4;
               details[detail] = poseIndex;
               details[detail + 1] = light;
               details[detail + 2] = overlay;
               details[detail + 3] = color;
               offsets[at] = pointer;
               targets[at] = 0L;
               pointer += box.size();
               at++;
            }
         }

         this.boxCount += at - this.count;
         this.count = at;
      }
   }

   long upload() {
      return uploads;
   }

   /** entities.whole_models: one entry for all its boxes, their poses come one after the other behind that of the model. */
   void addModel(WholeModel.Look look, Pose pose, DirectVertices target, @Nullable UvMapping mapping, int light, int overlay, int color) {
      if (look.vertexCount() == 0) {
         return;
      }

      int root = this.addPose(pose);
      ModelPart[] parts = look.parts;
      int[] parents = look.parents;

      if (flatPoses) {
         while (this.poses.length < root + 1 + parts.length) {
            this.moreRoom();
         }

         this.flat.grow(this.poses.length);
         this.flat.parts(root + 1, parts, parents, this.parents, this.moves);
         this.poseCount += parts.length;
         this.unfinished += parts.length;
      } else {
         for (int i = 0; i < parts.length; i++) {
            this.addPose(root + parents[i], parts[i]);
         }
      }

      this.boxCount += look.boxes.length - 1;
      this.add(look, target, mapping, light, overlay, color, root);
   }

   public int addPose(Pose pose) {
      int at = this.nextPose();
      if (this.pieceCount == 0 || this.boxCount - this.boxesAtPiece >= PIECE && !this.parts.areUnderWay()) {
         if (this.pieceCount * 2 == this.pieces.length) {
            this.pieces = Arrays.copyOf(this.pieces, this.pieces.length * 2);
         }

         this.pieces[this.pieceCount * 2] = this.count;
         this.pieces[this.pieceCount * 2 + 1] = at;
         this.pieceCount++;
         this.boxesAtPiece = this.boxCount;
         if (earlyPoses && !flatPoses && !this.noMoreEarly) {
            this.beginEarly(this.pieceCount - 1, at);
         }
      }

      if (this.parents[at] != -1) {
         this.parents[at] = -1;
      }

      this.poses[at].set(pose);
      if (flatPoses) {
         this.flat.root(at, pose, this.scratch[0]);
      }

      return at;
   }

   int addPose(int parent, ModelPart part) {
      int at = this.nextPose();
      if (flatPoses) {
         this.flat.part(at, this.parents[at] == parent, part, this.moves);
         this.parents[at] = parent;
         this.unfinished++;
         return at;
      }

      if (this.parents[at] != parent) {
         this.parents[at] = parent;
      }

      int move = at * 9;
      float[] moves = this.moves;
      if (!keptTurns
         || !same(moves[move], part.x)
         || !same(moves[move + 1], part.y)
         || !same(moves[move + 2], part.z)
         || !same(moves[move + 3], part.xRot)
         || !same(moves[move + 4], part.yRot)
         || !same(moves[move + 5], part.zRot)
         || !same(moves[move + 6], part.xScale)
         || !same(moves[move + 7], part.yScale)
         || !same(moves[move + 8], part.zScale)) {
         // Mostly it is still there from the last frame. What nobody writes, a helper's core needn't fetch again.
         moves[move] = part.x;
         moves[move + 1] = part.y;
         moves[move + 2] = part.z;
         moves[move + 3] = part.xRot;
         moves[move + 4] = part.yRot;
         moves[move + 5] = part.zRot;
         moves[move + 6] = part.xScale;
         moves[move + 7] = part.yScale;
         moves[move + 8] = part.zScale;
      }

      this.unfinished++;
      return at;
   }

   /** The pieces before the one that just began are complete. */
   private void beginEarly(int complete, int poses) {
      if (complete < EARLY_FROM) {
         return;
      }

      if (this.early == null) {
         this.early = EarlyPoses.start(this.poses, this.parents, this.moves, this.turns, this.pieces, this.scratch, this.posesBefore, this.boxesBefore);
         if (this.early == null) {
            this.noMoreEarly = true;
            return;
         }
      }

      if (this.early.pieces != this.pieces || this.early.poses != this.poses || !this.early.hasRoomFor(poses)) {
         // It only knows the arrays from before they grew. The rest is done at the end, as without it.
         this.noMoreEarly = true;
      } else {
         this.early.ready(complete);
      }
   }

   private int nextPose() {
      if (this.poseCount == this.poses.length) {
         this.moreRoom();
      }

      if (flatPoses) {
         this.flat.grow(this.poses.length);
      }

      return this.poseCount++;
   }

   private void moreRoom() {
      int from = this.poses.length;
      this.poses = Arrays.copyOf(this.poses, Math.max(64, from * 2));
      this.parents = Arrays.copyOf(this.parents, this.poses.length);
      this.moves = Arrays.copyOf(this.moves, this.poses.length * 9);
      this.turns = Arrays.copyOf(this.turns, this.poses.length * TURN);

      for (int i = from; i < this.poses.length; i++) {
         this.poses[i] = new PoseStack().last();
      }
   }

   private void finish(int at, Quaternionf turn) {
      finish(this.poses, this.parents, this.moves, this.turns, at, turn);
   }

   static void finish(Pose[] poses, int[] parents, float[] moves, float[] turns, int at, Quaternionf turn) {
      Pose pose = poses[at];
      pose.set(poses[parents[at]]);
      int move = at * 9;
      pose.translate(moves[move] / 16.0F, moves[move + 1] / 16.0F, moves[move + 2] / 16.0F);
      float turnX = moves[move + 3];
      float turnY = moves[move + 4];
      float turnZ = moves[move + 5];
      if (turnX != 0.0F || turnY != 0.0F || turnZ != 0.0F) {
         if (keptTurns) {
            int kept = at * TURN;
            if (same(turns[kept], turnX) && same(turns[kept + 1], turnY) && same(turns[kept + 2], turnZ)) {
               turn.set(turns[kept + 3], turns[kept + 4], turns[kept + 5], turns[kept + 6]);
            } else {
               turn.rotationZYX(turnZ, turnY, turnX);
               turns[kept] = turnX;
               turns[kept + 1] = turnY;
               turns[kept + 2] = turnZ;
               turns[kept + 3] = turn.x;
               turns[kept + 4] = turn.y;
               turns[kept + 5] = turn.z;
               turns[kept + 6] = turn.w;
            }
         } else {
            turn.rotationZYX(turnZ, turnY, turnX);
         }

         pose.rotate(turn);
      }

      float scaleX = moves[move + 6];
      float scaleY = moves[move + 7];
      float scaleZ = moves[move + 8];
      if (scaleX != 1.0F || scaleY != 1.0F || scaleZ != 1.0F) {
         pose.scale(scaleX, scaleY, scaleZ);
      }
   }

   /** The same bits: 0 and -0 are two. */
   private static boolean same(float a, float b) {
      return Float.floatToRawIntBits(a) == Float.floatToRawIntBits(b);
   }

   Pose poseNow(int at) {
      return this.poseNow(at, this.scratch[0].turn);
   }

   private Pose poseNow(int at, Quaternionf turn) {
      if (this.parents[at] >= 0) {
         this.poseNow(this.parents[at], turn);
         this.finish(at, turn);
      }

      return this.poses[at];
   }

   LateParts parts() {
      return this.parts;
   }

   public void add(ItemFaces.Slice faces, DirectVertices target, int[] tintLayers, int light, int overlay) {
      this.add(faces, target, tintLayers, light, overlay, -1, this.poseCount - 1);
   }

   private void add(LateShape shape, DirectVertices target, @Nullable Object extra, int light, int overlay, int color, int pose) {
      int at = this.count++;
      this.boxCount++;
      if (at == this.shapes.length) {
         this.shapes = Arrays.copyOf(this.shapes, at * 2);
         this.extras = Arrays.copyOf(this.extras, at * 2);
         this.details = Arrays.copyOf(this.details, at * 8);
         this.offsets = Arrays.copyOf(this.offsets, at * 2);
         this.targets = Arrays.copyOf(this.targets, at * 2);
      }

      this.shapes[at] = shape;
      this.extras[at] = extra;
      this.details[at * 4] = pose;
      this.details[at * 4 + 1] = light;
      this.details[at * 4 + 2] = overlay;
      this.details[at * 4 + 3] = color;
      this.offsets[at] = target.uranium$reserve(shape.vertexCount()) - this.memory.pointer;
      this.targets[at] = 0L;
   }

   /** Called before copy(). The card may write the boxes' corners itself, then takeBatch() has what it needs for that. */
   public void mayUseCard(long start, int size) {
      this.start = start;
      this.size = size;
      if (this.batch != null) {
         this.batch = null;
         CardCorners.neverSent();
      }

      if (CardCorners.isResting()) {
         // as without the part
         this.start = 0L;
         return;
      }

      if (this.order.length < this.count) {
         this.order = new int[this.shapes.length];
      }
   }

   /** The card still has to write corners of this upload. Then the game's copy has to come, takeBatch() is waiting for it. */
   public boolean waitsForCopy() {
      return this.batch != null;
   }

   public CardCorners.@Nullable Batch takeBatch() {
      CardCorners.Batch batch = this.batch;
      this.batch = null;
      return batch;
   }

   public void copy(ByteBuffer from, ByteBuffer to) {
      int size = from.remaining();
      long source = MemoryUtil.memAddress(from);
      long target = MemoryUtil.memAddress(to);
      long start = source - this.memory.pointer;
      long done = 0L;
      int box = Arrays.binarySearch(this.offsets, 0, this.count, start);

      for (int var15 = box < 0 ? -box - 1 : box; var15 < this.count && this.offsets[var15] < start + size; var15++) {
         long at = this.offsets[var15] - start;
         if (at > done) {
            MemoryUtil.memCopy(source + done, target + done, at - done);
         }

         this.targets[var15] = target + at;
         if (this.start != 0L) {
            this.order[this.ordered++] = var15;
         }

         done = at + this.shapes[var15].size();
      }

      if (done < size) {
         MemoryUtil.memCopy(source + done, target + done, size - done);
      }

      to.position(to.position() + size);
   }

   public void write() {
      if (this.count > 0) {
         if (this.early != null) {
            // before the card is asked: it may give up and free the memory the helpers write to
            EarlyPoses early = this.early;
            this.early = null;
            this.posesDone = this.pieces[early.finish() * 2 + 1];
            this.earlyForCard = early.forCard();
            this.posesBefore = this.poseCount * 5 / 4;
            this.boxesBefore = this.boxCount * 5 / 4;
         } else if (this.noMoreEarly) {
            this.posesBefore = this.poseCount * 5 / 4;
            this.boxesBefore = this.boxCount * 5 / 4;
         }

         int left = this.boxCount;
         if (this.start != 0L) {
            this.batch = CardCorners.take(this.shapes, this.extras, this.details, this.targets, this.order, this.ordered, this.boxCount, this.poseCount, this.start, this.size, this.earlyForCard);
            if (this.batch != null) {
               this.posesForCard = this.batch.poses();
               left -= this.batch.boxes();
            }
         }

         // The flat way has no Pose for the processor's boxes, each has to ask for its own. With many of them the old way is better.
         this.flatNow = flatPoses && this.batch != null && left <= this.poseCount / 4;
         if (this.flatNow) {
            Helpers.run(this.pieceCount, left * 120L + this.flat.nanos(), this);
         } else if (this.posesDone == 0) {
            Helpers.run(this.pieceCount, left * 120L + this.unfinished * 60L, this);
         } else if (left > 0 || this.posesDone < this.poseCount || this.posesForCard != this.earlyForCard) {
            Helpers.run(this.pieceCount, left * 120L + (long)(this.poseCount - this.posesDone) * NANOS_PER_POSE_FOR_CARD, this);
         }

         if (this.batch != null) {
            this.watch(this.batch);
         }
      }

      this.clear();
   }

   /** Now and then the processor works out some of the card's boxes too, to compare. All poses are finished here. */
   private void watch(CardCorners.Batch batch) {
      CardWatch watch = batch.watch();
      if (watch != null) {
         watch.begin();
         int step = Math.max(1, (batch.boxes() + 255) / 256);

         for (int i = 0; i < batch.boxes(); i += step) {
            int box = batch.box(i);
            LateShape shape = this.shapes[box];
            int pose = this.details[box * 4];
            if (shape instanceof WholeModel.Look look) {
               int inside = i - batch.firstOf(i);
               shape = look.boxes[inside];
               pose += look.poses[inside];
            }

            long place = watch.next(batch.target(i), shape.size());
            if (place == 0L) {
               break;
            }

            int[] details = this.details;
            shape.write(place, this.flatNow ? this.poseNow(pose) : this.poses[pose], this.extras[box], details[box * 4 + 1], details[box * 4 + 2], details[box * 4 + 3], this.scratch[0]);
         }
      }
   }

   public void clear() {
      if (this.early != null) {
         this.early.stop();
         this.earlyForCard = this.early.forCard();
         this.early = null;
      }

      if (this.poseCount > 0) {
         // the game also empties what is empty already, that says nothing about the last list
         this.flat.next(this.flatNow ? this.poseCount : 0);
      }

      this.flatNow = false;
      CardCorners.forgetAhead(this.earlyForCard);
      this.noMoreEarly = false;
      this.posesDone = 0;
      this.earlyForCard = 0L;
      this.count = 0;
      this.boxCount = 0;
      this.boxesAtPiece = 0;
      uploads++;
      this.poseCount = 0;
      this.unfinished = 0;
      this.pieceCount = 0;
      this.ordered = 0;
      this.start = 0L;
      this.posesForCard = 0L;
      this.parts.reset();
   }

   @Override
   public void run(int piece, int worker) {
      CubeVertices.Scratch scratch = this.scratch[worker];
      boolean last = piece == this.pieceCount - 1;
      int lastPose = last ? this.poseCount : this.pieces[piece * 2 + 3];

      if (this.flatNow) {
         int firstPose = this.pieces[piece * 2 + 1];
         this.flat.finish(firstPose, lastPose, this.poses, this.parents, this.moves, this.turns, scratch);
         this.flat.send(firstPose, lastPose, this.posesForCard);
         this.writeBoxes(piece, last, scratch);
         return;
      }

      boolean lieThere = this.posesForCard == this.earlyForCard;

      for (int i = lieThere ? Math.max(this.pieces[piece * 2 + 1], this.posesDone) : this.pieces[piece * 2 + 1]; i < lastPose; i++) {
         if (i >= this.posesDone && this.parents[i] >= 0) {
            this.finish(i, scratch.turn);
         }

         if (this.posesForCard != 0L) {
            CubeVertices.writePose(this.posesForCard + (long)i * CardCorners.POSE_BYTES, this.poses[i], scratch.vector);
         }
      }

      this.writeBoxes(piece, last, scratch);
   }

   private void writeBoxes(int piece, boolean last, CubeVertices.Scratch scratch) {
      int[] details = this.details;
      int lastBox = last ? this.count : this.pieces[piece * 2 + 2];

      for (int i = this.pieces[piece * 2]; i < lastBox; i++) {
         if (this.targets[i] == 0L) {
            continue;
         }

         if (this.shapes[i] instanceof WholeModel.Look look) {
            for (int box = 0; box < look.boxes.length; box++) {
               int pose = details[i * 4] + look.poses[box];
               look.boxes[box]
                  .write(
                     this.targets[i] + look.starts[box],
                     this.flatNow ? this.poseNow(pose, scratch.turn) : this.poses[pose],
                     this.extras[i],
                     details[i * 4 + 1],
                     details[i * 4 + 2],
                     details[i * 4 + 3],
                     scratch
                  );
            }
         } else {
            this.shapes[i]
               .write(this.targets[i], this.flatNow ? this.poseNow(details[i * 4], scratch.turn) : this.poses[details[i * 4]], this.extras[i], details[i * 4 + 1], details[i * 4 + 2], details[i * 4 + 3], scratch);
         }
      }
   }

   /** A vertex buffer that writes its models late. */
   public interface Holder {
      @Nullable LateModels uranium$lateModels();
   }
}
