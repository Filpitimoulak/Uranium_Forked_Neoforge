package dev.uranium.client.terrain;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * terrain.narrow_sight: leaves sections out of the draw lists that no straight line from the eye can reach, see SightSearch. The game's own list
 * stays as it is, so chunks are built and mobs are drawn as before.
 */
public final class NarrowSight {
   public static final boolean ON = UraniumMixinPlugin.states().isOn("terrain.narrow_sight");
   /** A search counts for every eye in a box this far around the place it was made for. */
   private static final double AROUND = 1.0;
   /** From here on the next search is made, beside the drawing. */
   private static final double SOON = 0.4;
   /** And here the last one ends. The rest is for the walk's swaying, which moves the picture but not the camera. */
   private static final double MOVED = 0.85;
   private static final int MOST_CHANGES = 256;
   private static final long LATER = 500_000_000L;
   /** Only Turns sets it, between two frames. */
   private static boolean resting;
   private Object[] drawn = new Object[1024];
   private int count;
   private @Nullable Found found;
   private @Nullable Found spare;
   private @Nullable CompletableFuture<Found> next;
   private boolean failed;
   private int searches;
   private long nanos;
   private int without;

   public static void use(boolean on) {
      resting = !on;
   }

   public Object[] drawn() {
      return this.drawn;
   }

   public int count() {
      return this.count;
   }

   /** For tests: how often it searched, how long that took altogether, and in how many frames it had no answer. */
   public int searches() {
      return this.searches;
   }

   public long nanos() {
      return this.nanos;
   }

   public int without() {
      return this.without;
   }

   public void forget() {
      this.found = null;
      this.spare = null;
      this.next = null;
      this.drawn = new Object[1024];
      this.count = 0;
   }

   /** False: nothing is known, draw everything. Otherwise drawn() and count() are the list without what can't be seen, in the same order. */
   public boolean pick(@Nullable ViewArea area, Object[] visible, int count, CameraRenderState camera) {
      if (resting) {
         // nobody writes down what changes meanwhile
         if (this.found != null || this.next != null) {
            this.forget();
         }

         return false;
      }

      if (area == null || this.failed || !camera.smartCull || camera.isFrustumCaptured) {
         return false;
      }

      Found found = this.lookAgain(area, camera.pos);
      if (found == null) {
         this.without++;
         return false;
      }

      if (this.drawn.length < count) {
         this.drawn = new Object[Math.max(count, this.drawn.length * 2)];
      }

      int kept = 0;

      for (int i = 0; i < count; i++) {
         RenderSection section = (RenderSection)visible[i];
         if (found.isKept(section.getSectionNode())) {
            this.drawn[kept++] = section;
         }
      }

      for (int i = kept; i < this.count; i++) {
         this.drawn[i] = null;
      }

      this.count = kept;
      return true;
   }

   private @Nullable Found lookAgain(ViewArea area, Vec3 eye) {
      Minecraft game = Minecraft.getInstance();
      // An eye inside a block looks out through its walls.
      if (game.level == null || game.level.getBlockState(BlockPos.containing(eye)).isSolidRender()) {
         return null;
      }

      if (this.next != null && this.next.isDone()) {
         Found made = null;

         try {
            made = this.next.join();
         } catch (RuntimeException e) {
            this.failed = true;
            Uranium.LOGGER.error("terrain.narrow_sight could not search and is off until the next start", e);
         }

         this.next = null;
         if (made != null) {
            this.searches++;
            this.nanos += made.nanos;
            this.spare = this.found;
            this.found = made;
         }
      }

      Found found = this.found;
      if (found != null && (found.area != area || !found.changesNothing())) {
         this.spare = found;
         this.found = found = null;
      }

      double far = found == null ? Double.POSITIVE_INFINITY : found.distance(eye);
      if (this.next == null && !this.failed && (far > SOON || found.stale && System.nanoTime() - found.madeAt > LATER)) {
         Found free = this.spare == null ? new Found() : this.spare;
         this.spare = null;
         if (free.prepare(area, eye)) {
            this.next = CompletableFuture.supplyAsync(free::search, Util.backgroundExecutor());
         } else {
            this.spare = free;
         }
      }

      return far <= MOVED ? found : null;
   }

   /** One search and what it was made for. Until it is done only the other thread touches it, afterwards only the one that draws. */
   private static final class Found {
      private final SightSearch search = new SightSearch();
      private @Nullable ViewArea area;
      private double eyeX;
      private double eyeY;
      private double eyeZ;
      private int lowX;
      private int lowY;
      private int lowZ;
      private int width;
      private int height;
      private int changes;
      private boolean stale;
      private long madeAt;
      private long nanos;

      private boolean prepare(ViewArea area, Vec3 eye) {
         SectionPos middle = area.getCameraSectionPos();
         int radius = area.getViewDistance();
         this.area = area;
         this.lowX = middle.x() - radius;
         this.lowY = area.minSectionY();
         this.lowZ = middle.z() - radius;
         this.width = radius * 2 + 1;
         this.height = area.sectionCount();
         this.eyeX = eye.x;
         this.eyeY = eye.y;
         this.eyeZ = eye.z;
         this.stale = false;
         // First the number, then the sections: what changes while it searches is looked at again before the answer is used.
         this.changes = ChangeLog.MESHES.next();
         double x = eye.x - this.lowX * 16.0;
         double y = eye.y - this.lowY * 16.0;
         double z = eye.z - this.lowZ * 16.0;
         // Above and below the world there are no sections to begin with.
         return x >= 0.0 && x < this.width * 16 && z >= 0.0 && z < this.width * 16 && y >= 0.0 && y < this.height * 16;
      }

      private Found search() {
         long start = System.nanoTime();
         double x = this.eyeX - this.lowX * 16.0;
         double y = this.eyeY - this.lowY * 16.0;
         double z = this.eyeZ - this.lowZ * 16.0;
         this.search
            .run(
               this.width,
               this.height,
               this.width,
               new double[]{x - AROUND, y - AROUND, z - AROUND},
               new double[]{x + AROUND, y + AROUND, z + AROUND},
               this::openings
            );
         this.madeAt = System.nanoTime();
         this.nanos = this.madeAt - start;
         return this;
      }

      private double distance(Vec3 eye) {
         return Math.max(Math.abs(eye.x - this.eyeX), Math.max(Math.abs(eye.y - this.eyeY), Math.abs(eye.z - this.eyeZ)));
      }

      private boolean isKept(long node) {
         int x = SectionPos.x(node) - this.lowX;
         int y = SectionPos.y(node) - this.lowY;
         int z = SectionPos.z(node) - this.lowZ;
         return !this.search.isIn(x, y, z) || this.search.isKept(x, y, z);
      }

      private Openings openings(int x, int y, int z) {
         BlockPos corner = new BlockPos((x + this.lowX) * 16, (y + this.lowY) * 16, (z + this.lowZ) * 16);
         RenderSection section = this.area.getRenderSectionAt(corner);
         long node = SectionPos.asLong(corner);
         if (section == null || section.getSectionNode() != node) {
            return Openings.OPEN;
         }

         Openings openings = NarrowSight.openings(section.getSectionMesh());
         // It may have moved to another place in the meantime.
         return section.getSectionNode() == node ? openings : Openings.OPEN;
      }

      private boolean changesNothing() {
         int next = ChangeLog.MESHES.next();
         if (next - this.changes > MOST_CHANGES) {
            return false;
         }

         for (; this.changes != next; this.changes++) {
            if (!(ChangeLog.MESHES.get(this.changes) instanceof RenderSection section)) {
               return false;
            }

            long node = section.getSectionNode();
            int x = SectionPos.x(node) - this.lowX;
            int y = SectionPos.y(node) - this.lowY;
            int z = SectionPos.z(node) - this.lowZ;
            Openings then = this.search.isIn(x, y, z) ? this.search.asked(x, y, z) : null;
            if (then != null) {
               Openings now = NarrowSight.openings(section.getSectionMesh());
               if (then == Openings.OPEN) {
                  // It can only have closed. What was found is still right, but later there will be less.
                  this.stale |= now != then;
               } else if (!now.same(then)) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   /** A section that isn't built yet, or was built in another mod's way, counts as open. */
   private static Openings openings(SectionMesh mesh) {
      Openings openings = mesh instanceof CompiledSectionMesh && mesh instanceof Openings.Holder holder ? holder.uranium$openings() : null;
      return openings == null ? Openings.OPEN : openings;
   }
}
