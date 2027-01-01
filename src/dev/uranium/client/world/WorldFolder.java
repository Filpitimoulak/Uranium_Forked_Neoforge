package dev.uranium.client.world;

import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;

/** Where a world of one's own is saved. */
public final class WorldFolder {
   private WorldFolder() {
   }

   /**
    * For the render thread. MinecraftServer.getWorldPath notes every folder it is asked for in a plain map, which the server's own thread fills while a
    * world opens. With NeoForge that is the first thing it does, and the game crashed when both did it in the same moment.
    */
   public static Path of(MinecraftServer server) {
      return server.storageSource.getLevelDirectory().path();
   }
}
