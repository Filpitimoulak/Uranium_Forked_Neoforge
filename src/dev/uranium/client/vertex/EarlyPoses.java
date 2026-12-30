package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.client.thread.Helpers;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;

/**
 * The poses of one upload, worked out by the helpers while the render thread still goes through the other mobs. Made anew for each upload,
 * so a helper that comes too late finds a finished one and never a piece of the next.
 */
final class EarlyPoses implements Helpers.Growing {
   private static final int NO_MORE = 1 << 30;
   private static final int HELPERS = 2;
   /** Only for the render thread, as all of this class but help(). */
   private static @Nullable EarlyPoses current;
   /** Its own fields and not those of LateModels: the render thread writes there for every box, and each time a helper would lose what it has read. */
   final Pose[] poses;
   private final int[] parents;
   private final float[] moves;
   final int[] pieces;
   private final CubeVertices.Scratch[] scratch;
   private final float[] turns;
   private long forCard;
   private final int room;
   private int begun = -1;
   private final AtomicInteger next = new AtomicInteger();
   private final AtomicInteger finished = new AtomicInteger();
   /** So many pieces are complete, nobody adds to them any more. Written after everything in them. */
   private volatile int ready;
   private volatile @Nullable Throwable failure;

   private EarlyPoses(Pose[] poses, int[] parents, float[] moves, float[] turns, int[] pieces, CubeVertices.Scratch[] scratch, long forCard, int room) {
      this.poses = poses;
      this.parents = parents;
      this.moves = moves;
      this.pieces = pieces;
      this.scratch = scratch;
      this.turns = turns;
      this.forCard = forCard;
      this.room = room;
   }

   /** Null: the helpers have something else. */
   static @Nullable EarlyPoses start(
      Pose[] poses, int[] parents, float[] moves, float[] turns, int[] pieces, CubeVertices.Scratch[] scratch, int posesBefore, int boxesBefore
   ) {
      if (current != null) {
         return null;
      }

      long forCard = posesBefore == 0 ? 0L : CardCorners.memoryAhead(posesBefore, boxesBefore);
      EarlyPoses early = new EarlyPoses(poses, parents, moves, turns, pieces, scratch, forCard, forCard == 0L ? Integer.MAX_VALUE : posesBefore);
      if (!Helpers.open(early, HELPERS)) {
         CardCorners.forgetAhead(forCard);
         return null;
      }

      current = early;
      return early;
   }

   /** Before memory is freed that the helpers may write to. */
   static void stopAll() {
      EarlyPoses early = current;
      if (early != null) {
         early.stop();
         early.forCard = 0L;
      }
   }

   boolean hasRoomFor(int poses) {
      return poses <= this.room;
   }

   long forCard() {
      return this.forCard;
   }

   private void work(int piece, int worker) {
      Pose[] poses = this.poses;
      int[] parents = this.parents;
      float[] moves = this.moves;
      CubeVertices.Scratch scratch = this.scratch[worker];
      float[] turns = this.turns;
      long out = this.forCard;
      int end = this.pieces[piece * 2 + 3];

      for (int i = this.pieces[piece * 2 + 1]; i < end; i++) {
         if (parents[i] >= 0) {
            LateModels.finish(poses, parents, moves, turns, i, scratch.turn);
         }

         if (out != 0L) {
            CubeVertices.writePose(out + (long)i * CardCorners.POSE_BYTES, poses[i], scratch.vector);
         }
      }
   }

   void ready(int pieces) {
      this.ready = pieces;
   }

   @Override
   public boolean help(int worker) {
      int piece = this.next.get();
      if (piece >= this.ready) {
         return false;
      }

      if (this.next.compareAndSet(piece, piece + 1)) {
         try {
            this.work(piece, worker);
         } catch (Throwable e) {
            this.failure = e;
         }

         this.finished.incrementAndGet();
      }

      return true;
   }

   /** Does what is left, waits for the others and says how many pieces are done. */
   int finish() {
      while (this.help(0)) {
      }

      int pieces = this.stop();
      switch (this.failure) {
         case null -> {
            return pieces;
         }
         case RuntimeException e -> throw e;
         case Error e -> throw e;
         case Throwable e -> throw new IllegalStateException(e);
      }
   }

   /** Afterwards nobody touches the poses any more. */
   int stop() {
      if (this.begun >= 0) {
         return this.begun;
      }

      Helpers.close(this);
      current = null;
      int begun = this.next.getAndSet(NO_MORE);

      while (this.finished.get() < begun) {
         Thread.onSpinWait();
      }

      this.begun = begun;
      return begun;
   }
}
