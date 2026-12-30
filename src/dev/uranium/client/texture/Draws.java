package dev.uranium.client.texture;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;

/** Which moving textures are drawn in a tick, and which step of each. */
final class Draws {
   final Kind blits = new Kind();
   final Kind blends = new Kind();

   void add(SpriteContents.AnimationState state, long step) {
      Kind kind = ((MovingState)state).uranium$blends() ? this.blends : this.blits;
      kind.states.add(state);
      kind.steps.add(step);
   }

   boolean isEmpty() {
      return this.blits.states.isEmpty() && this.blends.states.isEmpty();
   }

   void clear() {
      this.blits.clear();
      this.blends.clear();
   }

   boolean isSame(Draws other) {
      return this.blits.isSame(other.blits) && this.blends.isSame(other.blends);
   }

   static final class Kind {
      final List<SpriteContents.AnimationState> states = new ArrayList<>();
      final LongArrayList steps = new LongArrayList();

      private void clear() {
         this.states.clear();
         this.steps.clear();
      }

      private boolean isSame(Kind other) {
         return this.steps.equals(other.steps) && this.states.equals(other.states);
      }
   }
}
