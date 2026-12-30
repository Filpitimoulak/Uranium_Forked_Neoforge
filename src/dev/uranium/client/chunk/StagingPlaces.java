package dev.uranium.client.chunk;

import com.mojang.blaze3d.vertex.StagingBuffer;
import java.nio.ByteBuffer;
import java.util.function.BooleanSupplier;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * The buffer in which finished meshes wait for the graphics card. The game copies a mesh into it while it holds the lock that the render thread
 * needs in every frame. Here a builder only takes its place under the lock, copies without it, and takes the lock again to hand the mesh in.
 */
public interface StagingPlaces {
   /** Under the lock: one place for all the meshes, one behind the other, and a handle for each. Gives back where it begins. 0: no room now. */
   long uranium$reserve(ByteBuffer[] meshes, StagingBuffer.@Nullable BufferHandle[] handles);

   /** Without the lock, once for every place. */
   void uranium$copied();

   /** Under the lock: the memory is about to go away. Waits for the copies that are under way, afterwards there are no new places. */
   void uranium$shut();

   boolean uranium$isShut();

   int uranium$size();

   interface Owner {
      StagingBuffer uranium$stagingBuffer();
   }

   /** What a builder has copied already and now hands in. */
   final class Copied {
      private static final ThreadLocal<@Nullable Copied> NOW = new ThreadLocal<>();
      private final ByteBuffer[] meshes;
      private final StagingBuffer.@Nullable BufferHandle[] handles;

      private Copied(ByteBuffer[] meshes) {
         this.meshes = meshes;
         this.handles = new StagingBuffer.BufferHandle[meshes.length];
      }

      /** The place of a mesh that was copied by this thread. It belongs to the caller from now on. Null: copy it as before. */
      public static StagingBuffer.@Nullable BufferHandle take(ByteBuffer mesh) {
         Copied copied = NOW.get();
         if (copied != null) {
            for (int i = 0; i < copied.meshes.length; i++) {
               if (copied.meshes[i] == mesh && copied.handles[i] != null) {
                  StagingBuffer.BufferHandle handle = copied.handles[i];
                  copied.handles[i] = null;
                  return handle;
               }
            }
         }

         return null;
      }

      /** Runs the game's own way of handing in, only without its copies. False if there is no room yet, then the game comes again. */
      public static boolean handIn(SectionRenderDispatcher dispatcher, @Nullable ByteBuffer vertices, @Nullable ByteBuffer indices, BooleanSupplier game) {
         StagingPlaces staging = (StagingPlaces)((Owner)dispatcher).uranium$stagingBuffer();
         ByteBuffer[] meshes = vertices == null
            ? indices == null ? new ByteBuffer[0] : new ByteBuffer[]{indices}
            : indices == null ? new ByteBuffer[]{vertices} : new ByteBuffer[]{vertices, indices};
         long size = 0L;

         for (ByteBuffer mesh : meshes) {
            size += mesh.remaining();
         }

         if (size == 0L || size > staging.uranium$size()) {
            return game.getAsBoolean();
         }

         Copied copied = new Copied(meshes);
         long address;
         dispatcher.lock();

         try {
            if (staging.uranium$isShut()) {
               // The world is gone, nobody will ever draw this. The game would write into memory that isn't its own any more.
               return true;
            }

            address = staging.uranium$reserve(meshes, copied.handles);
         } finally {
            dispatcher.unlock();
         }

         if (address == 0L) {
            return false;
         }

         try {
            for (ByteBuffer mesh : meshes) {
               MemoryUtil.memCopy(MemoryUtil.memAddress(mesh), address, mesh.remaining());
               address += mesh.remaining();
            }
         } finally {
            staging.uranium$copied();
         }

         NOW.set(copied);

         try {
            return game.getAsBoolean();
         } finally {
            NOW.remove();
            copied.giveBackTheRest(dispatcher);
         }
      }

      private void giveBackTheRest(SectionRenderDispatcher dispatcher) {
         for (StagingBuffer.BufferHandle handle : this.handles) {
            if (handle != null) {
               dispatcher.lock();

               try {
                  handle.close();
               } finally {
                  dispatcher.unlock();
               }
            }
         }
      }
   }
}
