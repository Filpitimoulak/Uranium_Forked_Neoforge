package dev.uranium.client.vulkan;

import org.jspecify.annotations.Nullable;

/**
 * The mask that keeps water out of boats. The game empties it in every frame, a picture as large as the window, and the card waits for that.
 * Only the ground's shader reads it, and only the kind of it that is taken while a boat drew into the mask in the same frame.
 */
public final class UnreadMask {
   private static @Nullable Object unread;

   private UnreadMask() {
   }

   public static void set(Object mask, boolean read) {
      unread = read ? null : mask;
   }

   /** By identity: another picture of the same size and kind may be somebody else's. */
   public static boolean isUnread(Object target) {
      return unread == target;
   }
}
