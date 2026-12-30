package dev.uranium.world;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.debug.DebugSubscriptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

public final class TouchedBlocks {
   private static final ClassValue<Boolean> REACTS = overrides(
      BlockBehaviour.class, "entityInside", BlockState.class, Level.class, BlockPos.class, Entity.class, InsideBlockEffectApplier.class, boolean.class
   );
   private static final ClassValue<Boolean> CURIOUS = overrides(Entity.class, "onInsideBlock", BlockState.class, BooleanSupplier.class);
   private static final double MARGIN = 1.0E-4;
   private static final int MOST = 128;

   private TouchedBlocks() {
   }

   private static ClassValue<Boolean> overrides(final Class<?> base, final String method, final Class<?>... parameters) {
      return new ClassValue<Boolean>() {
         protected Boolean computeValue(Class<?> kind) {
            for (Class<?> type = kind; type != null && type != base; type = type.getSuperclass()) {
               try {
                  type.getDeclaredMethod(method, parameters);
                  return true;
               } catch (LinkageError | RuntimeException e) {
                  return true;
               } catch (NoSuchMethodException var4) {
               }
            }

            return false;
         }
      };
   }

   static boolean reacts(BlockState state) {
      return state instanceof TouchedBlocks.State known ? known.uranium$reacts() : findOut(state);
   }

   private static boolean matters(BlockState state, boolean isFalling) {
      return reacts(state) || isFalling && !state.isAir() && state.is(BlockTags.FALL_DAMAGE_RESETTING);
   }

   public static boolean findOut(BlockState state) {
      return !state.isAir() && (REACTS.get(state.getBlock().getClass()) || !state.getFluidState().isEmpty());
   }

   public static boolean needsAll(Entity entity) {
      return CURIOUS.get(entity.getClass())
         || entity.level() instanceof ServerLevel level
            && level.getServer().debugSubscribers().hasAnySubscriberFor(DebugSubscriptions.ENTITY_BLOCK_INTERSECTIONS);
   }

   public static boolean mayReact(Level level, AABB from, AABB to, boolean isFalling) {
      TouchedBlocks.Area area = TouchedBlocks.Area.between(from, to);
      if (area.size() <= 128L && area.size() > 0L) {
         for (int chunkX = SectionPos.blockToSectionCoord(area.x0); chunkX <= SectionPos.blockToSectionCoord(area.x1); chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(area.z0); chunkZ <= SectionPos.blockToSectionCoord(area.z1); chunkZ++) {
               LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
               if (chunk == null || chunk.getClass() != LevelChunk.class || mayReact(chunk, area, isFalling)) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static boolean mayReact(LevelChunk chunk, TouchedBlocks.Area area, boolean isFalling) {
      int x0 = Math.max(area.x0, chunk.getPos().getMinBlockX());
      int x1 = Math.min(area.x1, chunk.getPos().getMaxBlockX());
      int z0 = Math.max(area.z0, chunk.getPos().getMinBlockZ());
      int z1 = Math.min(area.z1, chunk.getPos().getMaxBlockZ());
      LevelChunkSection[] sections = chunk.getSections();
      int last = Math.min(sections.length - 1, SectionPos.blockToSectionCoord(area.y1) - chunk.getMinSectionY());

      for (int i = Math.max(0, SectionPos.blockToSectionCoord(area.y0) - chunk.getMinSectionY()); i <= last; i++) {
         LevelChunkSection section = sections[i];
         if (!section.hasOnlyAir()) {
            int bottom = SectionPos.sectionToBlockCoord(chunk.getMinSectionY() + i);

            for (int y = Math.max(area.y0, bottom); y <= Math.min(area.y1, bottom + 15); y++) {
               for (int z = z0; z <= z1; z++) {
                  for (int x = x0; x <= x1; x++) {
                     if (matters(section.getBlockState(x & 15, y & 15, z & 15), isFalling)) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   record Area(int x0, int y0, int z0, int x1, int y1, int z1) {
      static TouchedBlocks.Area between(AABB from, AABB to) {
         return new TouchedBlocks.Area(
            Mth.floor(Math.min(from.minX, to.minX) - 1.0E-4),
            Mth.floor(Math.min(from.minY, to.minY) - 1.0E-4),
            Mth.floor(Math.min(from.minZ, to.minZ) - 1.0E-4),
            Mth.floor(Math.max(from.maxX, to.maxX) + 1.0E-4),
            Mth.floor(Math.max(from.maxY, to.maxY) + 1.0E-4),
            Mth.floor(Math.max(from.maxZ, to.maxZ) + 1.0E-4)
         );
      }

      long size() {
         return (this.x1 - this.x0 + 1L) * (this.y1 - this.y0 + 1L) * (this.z1 - this.z0 + 1L);
      }
   }

   public interface State {
      boolean uranium$reacts();
   }
}
