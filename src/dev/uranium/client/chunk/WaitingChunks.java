package dev.uranium.client.chunk;

/** The packets that wait for the render thread, asked for new chunks. */
public interface WaitingChunks {
   /** Handles the packets in their order. In front of one new chunk too many it stops, and the rest comes in the next frame. */
   void uranium$handleFew(Helpings helpings, long now, Runnable handle);
}
