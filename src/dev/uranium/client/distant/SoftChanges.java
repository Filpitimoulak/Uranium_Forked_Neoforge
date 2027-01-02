package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.distant.LandView;
import dev.uranium.mixin.UraniumMixinPlugin;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.joml.Vector4f;

/**
 * Soft Changes: where land gets finer or coarser, the old pieces stay for a moment, and the picture goes over from them to the new ones pixel by pixel. Each
 * pixel belongs to one of the two all the time, so there is never a hole. The same at the border to new real chunks, see RealChunks.
 * The card has the start of the change in LandPlaces, distant_land.fsh works out the rest.
 */
public final class SoftChanges {
   private static final String NAME = "distant.soft_changes";
   public static final boolean USUALLY_ON = false;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);
   /** The clock of the pieces: a step in milliseconds, how many steps a change takes, and after how many the clock starts again. */
   /** In milliseconds. Longer to look at it: with 400 a change lasts 2.8 seconds. */
   private static final int STEP = Math.max(1, Integer.getInteger("uranium.distant.soft_step", 50));
   static final int LENGTH = 7;
   private static final int ROUND = 31;
   /** The clock of the chunks starts again after this many hundredths of a second. */
   private static final int CHUNK_ROUND = 1000;
   /** More at once are changed as if this were off: after a teleport, or in a very fast flight. */
   private static final int MOST_PIECES = 256;
   private static final int FEW_QUADS = 200000;
   private final LandMemory memory;
   /** Old pieces that are drawn although they aren't chosen any more. */
   private final List<LandPiece> leaving = new ArrayList<>();
   private final List<LandPiece> arriving = new ArrayList<>();
   private int mark;
   /** Land changes all the time in a replay, and somebody is filming it. So there it always changes softly, and takes twice as long. */
   private static volatile boolean replay;
   /** After a jump in time everything is another moment at once, as the blocks nearby are. */
   private static volatile boolean jump;

   SoftChanges(LandMemory memory) {
      this.memory = memory;
   }

   public static boolean isOn() {
      return on;
   }

   /** With the first and the last frame of a replay. */
   static void inReplay(boolean replay) {
      SoftChanges.replay = replay;
      SoftChanges.jump = false;
   }

   static void jump(boolean jump) {
      SoftChanges.jump = jump;
   }

   /** Whether a replay is shown, where changes of the land are seen from everywhere. */
   static boolean isReplay() {
      return replay;
   }

   private static boolean isSoft() {
      return (on || replay) && !jump;
   }

   private static int step() {
      return replay ? 2 * STEP : STEP;
   }

   public static void turn(boolean on) {
      if (on != SoftChanges.on) {
         SoftChanges.on = on;

         try {
            UraniumMixinPlugin.states().choices().set(NAME, on, USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the changes of distant land", e);
         }
      }
   }

   /** How long real chunks take to replace the land, in hundredths of a second: the game's own Chunk Fade. */
   static int border() {
      return isSoft() ? Math.clamp(Math.round(Minecraft.getInstance().options.chunkSectionFadeInTime().get() * 100.0), 0, 200) : 0;
   }

   /** What the shader reads as LandChange. */
   static Vector4f clocks(long now, boolean isChunkChanging) {
      return new Vector4f(now % (step() * ROUND) / (float)step(), LENGTH, isChunkChanging ? border() : 0.0F, now % (CHUNK_ROUND * 10L) / 10.0F);
   }

   /** Changes begin with the next step of the clock. */
   private static long start(long now) {
      return (now / step() + 1L) * step();
   }

   /** The start of a change as the shader reads it, never 0 and never 63, which stand for none. */
   static int code(long start, boolean leaves) {
      return 1 + (int)(start / step() % ROUND) * 2 + (leaves ? 1 : 0);
   }

   /** The same for a chunk, never 0. */
   static int chunk(long start) {
      return 1 + (int)(start / 10L % CHUNK_ROUND);
   }

   List<LandPiece> leaving() {
      return this.leaving;
   }

   boolean isEmpty() {
      return this.leaving.isEmpty() && this.arriving.isEmpty();
   }

   /** After another choice. Only what covers the same place as something that goes is changed softly, everything else is simply there. */
   void chosen(List<LandPiece> before, List<LandPiece> after, long now) {
      if (!isSoft() || before.isEmpty()) {
         return;
      }

      int old = this.mark + 1;
      this.mark += 2;
      long all = 0L;

      for (LandPiece piece : before) {
         piece.mark = old;
      }

      List<LandPiece> come = new ArrayList<>();
      LongOpenHashSet comeKeys = new LongOpenHashSet();

      for (LandPiece piece : after) {
         all += piece.shape.count();
         if (piece.mark != old) {
            come.add(piece);
            comeKeys.add(piece.key);
         }

         piece.mark = this.mark;
      }

      // What was on its way out and is wanted again just stays, also if this change isn't a soft one.
      for (int i = this.leaving.size() - 1; i >= 0; i--) {
         LandPiece piece = this.leaving.get(i);
         if (piece.mark == this.mark && !piece.isLeft) {
            this.leaving.remove(i);
            this.end(piece);
         }
      }

      if (come.isEmpty() || come.size() > MOST_PIECES) {
         return;
      }

      List<LandPiece> go = new ArrayList<>();
      LongOpenHashSet goKeys = new LongOpenHashSet();
      long quads = 0L;

      for (LandPiece piece : before) {
         if (piece.mark == old && !piece.gone && piece.shape.count() > 0) {
            go.add(piece);
            goKeys.add(piece.key);
            quads += piece.shape.count();
         }
      }

      if (go.isEmpty() || go.size() > MOST_PIECES || quads > Math.max(FEW_QUADS, all / 8L)) {
         return;
      }

      go.removeIf(piece -> !isPartOf(piece.key, comeKeys) && !hasPart(piece.key, come));
      come.removeIf(piece -> !isPartOf(piece.key, goKeys) && !hasPart(piece.key, go));

      for (LandPiece piece : come) {
         this.arrive(piece, now);
      }

      for (LandPiece piece : go) {
         this.leave(piece, now);
      }
   }

   /** One piece was made anew. True if its old land stays for a moment, then its memory is given back later. */
   boolean replaced(LandPiece old, LandPiece piece, long now) {
      if (!isSoft() || old.gone || old.shape.count() == 0 || this.leaving.size() >= MOST_PIECES) {
         return false;
      }

      this.arrive(piece, now);
      this.leave(old, now);
      return true;
   }

   private static boolean isPartOf(long key, LongOpenHashSet keys) {
      int level = LandView.level(key);
      int x = LandView.tileX(key);
      int z = LandView.tileZ(key);

      for (int up = 0; level + up <= 20; up++) {
         if (keys.contains(LandView.key(level + up, x >> up, z >> up))) {
            return true;
         }
      }

      return false;
   }

   private static boolean hasPart(long key, List<LandPiece> pieces) {
      int level = LandView.level(key);
      int x = LandView.tileX(key);
      int z = LandView.tileZ(key);

      for (LandPiece piece : pieces) {
         int up = level - LandView.level(piece.key);
         if (up >= 0 && LandView.tileX(piece.key) >> up == x && LandView.tileZ(piece.key) >> up == z) {
            return true;
         }
      }

      return false;
   }

   private void arrive(LandPiece piece, long now) {
      // It can come back while it goes.
      this.leaving.remove(piece);
      if (piece.shape.count() > 0) {
         piece.changedAt = start(now);
         piece.isChanging = true;
         this.memory.mark(piece, code(piece.changedAt, false));
         if (!this.arriving.contains(piece)) {
            this.arriving.add(piece);
         }
      }
   }

   private void leave(LandPiece piece, long now) {
      this.arriving.remove(piece);
      piece.changedAt = start(now);
      piece.isChanging = true;
      this.memory.mark(piece, code(piece.changedAt, true));
      if (!this.leaving.contains(piece)) {
         this.leaving.add(piece);
      }
   }

   /** Whether the memory of this piece is still needed. It is given back when the change is over. */
   boolean keeps(LandPiece piece) {
      if (this.leaving.contains(piece)) {
         piece.isLeft = true;
         return true;
      }

      this.arriving.remove(piece);
      return false;
   }

   boolean isBusy() {
      return !this.leaving.isEmpty() || !this.arriving.isEmpty();
   }

   /** Whether any change is over, so that the card has to hear of it. */
   boolean finish(long now, boolean all) {
      boolean some = false;

      for (int i = this.leaving.size() - 1; i >= 0; i--) {
         LandPiece piece = this.leaving.get(i);
         if (all || !isSoft() || now - piece.changedAt > LENGTH * step()) {
            this.leaving.remove(i);
            this.end(piece);
            some = true;
         }
      }

      for (int i = this.arriving.size() - 1; i >= 0; i--) {
         LandPiece piece = this.arriving.get(i);
         if (all || !isSoft() || now - piece.changedAt > LENGTH * step()) {
            this.arriving.remove(i);
            this.end(piece);
            some = true;
         }
      }

      return some;
   }

   private void end(LandPiece piece) {
      piece.isChanging = false;
      if (piece.isLeft) {
         piece.isLeft = false;
         piece.gone = true;
         this.memory.remove(piece.first, piece.shape);
      } else {
         this.memory.mark(piece, 0);
      }
   }

   int mostQuads() {
      int most = 0;

      for (LandPiece piece : this.leaving) {
         most = Math.max(most, piece.shape.count());
      }

      return most;
   }
}
