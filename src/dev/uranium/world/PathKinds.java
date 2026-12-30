package dev.uranium.world;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;

/** Which kind of way the tags give a block. The game goes through all kinds and asks for the tag of each, for every block it looks at. New tags make everything be asked anew. */
public final class PathKinds {
   /** Only a measurement in one game changes it, between two ticks. */
   private static boolean on = true;

   public static void use(boolean on) {
      PathKinds.on = on;
   }

   public static boolean used() {
      return on;
   }

   private static final PathType[] NONE = new PathType[0];
   private static volatile int tags;
   private final int asOf;
   private final PathType[] found;

   /** On every block state. */
   public interface Known {
      PathKinds uranium$pathKinds();

      void uranium$pathKinds(PathKinds kinds);
   }

   private PathKinds(int asOf, PathType[] found) {
      this.asOf = asOf;
      this.found = found;
   }

   public static void tagsChange() {
      tags++;
   }

   /** The first of these that fits, alone, or nothing. */
   public static PathType[] of(BlockState state, PathType[] all) {
      Known known = (Known)(Object)state;
      PathKinds kinds = known.uranium$pathKinds();
      int now = tags;
      if (kinds == null || kinds.asOf != now) {
         PathType[] found = NONE;

         for (PathType type : all) {
            if (type.isForState(state)) {
               found = new PathType[] {type};
               break;
            }
         }

         kinds = new PathKinds(now, found);
         known.uranium$pathKinds(kinds);
      }

      return kinds.found;
   }
}
