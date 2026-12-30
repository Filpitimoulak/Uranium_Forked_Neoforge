package dev.uranium.client.distant;

/**
 * When the dense list of far land takes a rest, because it costs more than drawing without it.
 *
 * That is so if more than two elevenths of the rectangles that were looked at come into it: then much of what the first turn draws lies behind something or
 * between the pixels by now. It happens from high up, where a rectangle is smaller than a pixel, when the camera turns or TAA shifts the picture. With
 * a tenth of them in the list it clearly saves time, with a sixth hardly any, and from a fifth on it costs some.
 * If the list is too short for them, all land is drawn once more without it, which costs far more, so that ends sooner.
 */
final class ListRest {
   /** The numbers come back a few frames later, and the list needs some frames to grow. */
   private static final int SETTLED = 16;
   private static final int ANSWERED = 5;
   private static final int TOO_OFTEN = 8;
   private static final long SHORTEST = 10_000_000_000L;
   private static final long LONGEST = 160_000_000_000L;
   private final int room;
   private int frames;
   private int dear;
   private long length = SHORTEST;
   private long until;
   private boolean rests;

   ListRest(int room) {
      this.room = room;
   }

   /** Before each frame: whether there is enough land for a list at all, and how many rectangles the last known one had, out of how many. */
   boolean pays(boolean enough, long listed, long looked, long now) {
      if (this.rests && now - this.until < 0L) {
         return false;
      }

      if (this.rests || !enough) {
         this.rests = false;
         this.frames = 0;
         this.dear = 0;
         return enough;
      }

      this.frames++;
      if (this.frames > ANSWERED && listed > this.room) {
         // Three frames of these are enough.
         this.dear += 3;
      } else if (this.frames > SETTLED) {
         this.dear = listed * 11L > looked * 2L ? this.dear + 1 : 0;
      }

      if (this.dear >= TOO_OFTEN) {
         this.rests = true;
         this.until = now + this.length;
         this.length = Math.min(2L * this.length, LONGEST);
         return false;
      }

      if (this.frames > 100 * SETTLED) {
         this.length = SHORTEST;
      }

      return true;
   }
}
