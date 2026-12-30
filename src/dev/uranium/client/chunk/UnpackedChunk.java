package dev.uranium.client.chunk;

import dev.uranium.world.SkySources;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.jspecify.annotations.Nullable;

public final class UnpackedChunk {
   private static volatile boolean needsLightSources = true;
   private final Level level;
   private final LevelChunkSection[] sections;
   private final @Nullable ChunkSkyLightSources lightSources;

   private UnpackedChunk(Level level, LevelChunkSection[] sections, @Nullable ChunkSkyLightSources lightSources) {
      this.level = level;
      this.sections = sections;
      this.lightSources = lightSources;
   }

   public static void prepare(@Nullable ClientLevel level, ClientboundLevelChunkPacketData sent) {
      if (level != null) {
         try {
            LevelChunkSection[] sections = new LevelChunkSection[level.getSectionsCount()];
            FriendlyByteBuf buffer = sent.getReadBuffer();

            for (int i = 0; i < sections.length; i++) {
               sections[i] = new LevelChunkSection(level.palettedContainerFactory());
               sections[i].read(buffer);
            }

            ChunkSkyLightSources lightSources = null;
            if (needsLightSources) {
               lightSources = new ChunkSkyLightSources(level);
               SkySources.fill(sections, level.getMinSectionY(), lightSources.minY, lightSources.heightmap);
            }

            ((UnpackedChunk.Holder)sent).uranium$set(new UnpackedChunk(level, sections, lightSources));
         } catch (RuntimeException e) {
            ((UnpackedChunk.Holder)sent).uranium$set(null);
         }
      }
   }

   public static @Nullable UnpackedChunk putInto(LevelChunk chunk, ClientboundLevelChunkPacketData sent) {
      UnpackedChunk unpacked = ((UnpackedChunk.Holder)sent).uranium$get();
      ((UnpackedChunk.Holder)sent).uranium$set(null);
      if (unpacked != null && unpacked.level == chunk.getLevel()) {
         System.arraycopy(unpacked.sections, 0, chunk.getSections(), 0, unpacked.sections.length);
         return unpacked;
      } else {
         return null;
      }
   }

   public boolean giveLightSources(LevelChunk chunk) {
      needsLightSources = chunk.skyLightSources != null;
      if (this.lightSources != null && chunk.skyLightSources != null) {
         chunk.skyLightSources = this.lightSources;
         return true;
      } else {
         return false;
      }
   }

   public interface BatchTime {
      void uranium$leaveOut(long nanos);
   }

   public interface Holder {
      void uranium$set(@Nullable UnpackedChunk var1);

      @Nullable UnpackedChunk uranium$get();
   }
}
