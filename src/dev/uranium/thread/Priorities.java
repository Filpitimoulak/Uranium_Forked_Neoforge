package dev.uranium.thread;

/** Java's priorities of threads that share the processor for long. Windows keeps to them, Linux does nothing with them. */
public final class Priorities {
   /** Threads that make, light, build, read and write chunks. */
   public static final int CHUNKS = 4;
   /** Distant land, usually. */
   public static final int LAND = 1;
   /** Distant land while much of it is missing in view. Above the chunk threads, so never while the game's chunks are late, see ServerFirst. */
   public static final int LAND_IN_A_HURRY = 5;

   private Priorities() {
   }
}
