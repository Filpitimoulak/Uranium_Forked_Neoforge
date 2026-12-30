package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Arrays;
import java.util.function.LongPredicate;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/**
 * Night Lights: the torches, lanterns and other lights of the buildings on one tile, and what is needed to draw them. Every one is a block that the game puts
 * there. Known up to level 2, where far land still has its buildings block by block.
 */
public final class Lamps {
   public static final String NAME = "distant.night_lights";
   /** What players get who never chose. */
   public static final boolean USUALLY_ON = true;
   /** Weaker lights are hardly seen from outside. */
   private static final int LEAST = 7;
   /** Where a window is lit from behind: this many blocks from a lamp. */
   private static final int ROOM = 6;
   private static final int MOST = 1024;
   /** Below the roof of an explored building this many blocks still belong to it. */
   private static final int HOUSE = 16;
   static final int AROUND = 16;
   private static final int WARM = 0;
   private static final int RED = 1;
   private static final int BLUE = 2;
   private static final int WHITE = 3;
   public static final int TORCH = 0;
   public static final int CUBE = 1;
   public static final int WINDOW = 2;
   /** The surface of lava, which far land draws as bright as it is. Never saved: worlds that were explored before have TORCH there, see own. */
   public static final int LAVA = 3;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);
   /** All lights in and around the tile, one long each: x and z from its corner and y above -2048, then how bright they are, their color and their shape. */
   private final LongArrayList all = new LongArrayList();

   private Lamps() {
   }

   public static boolean isOn() {
      return on;
   }

   /** Only for land that is made from now on. The lights themselves are drawn or not at once. */
   public static void use(boolean on) {
      Lamps.on = on;
   }

   private static long pack(int x, int y, int z, int light, int color, int shape) {
      return (long)(x + 64) << 40 | (long)(z + 64) << 28 | (long)(y - LandQuads.LOWEST) << 12 | light << 8 | color << 4 | shape;
   }

   public static int x(long lamp) {
      return (int)(lamp >> 40) - 64;
   }

   public static int z(long lamp) {
      return (int)(lamp >> 28 & 4095L) - 64;
   }

   public static int y(long lamp) {
      return (int)(lamp >> 12 & 65535L) + LandQuads.LOWEST;
   }

   public static int light(long lamp) {
      return (int)lamp >> 8 & 15;
   }

   public static int color(long lamp) {
      return (int)lamp >> 4 & 15;
   }

   public static int shape(long lamp) {
      return (int)lamp & 15;
   }

   private static int color(BlockState block) {
      if (block.is(Blocks.LAVA) || block.is(BlockTags.FIRE) && !block.is(Blocks.SOUL_FIRE) || block.is(BlockTags.CAMPFIRES) && !block.is(Blocks.SOUL_CAMPFIRE) || block.is(Blocks.CRYING_OBSIDIAN)) {
         return RED;
      } else if (block.is(Blocks.SOUL_TORCH) || block.is(Blocks.SOUL_WALL_TORCH) || block.is(Blocks.SOUL_LANTERN) || block.is(Blocks.SOUL_FIRE) || block.is(Blocks.SOUL_CAMPFIRE)) {
         return BLUE;
      } else {
         return block.is(Blocks.SEA_LANTERN) || block.is(Blocks.END_ROD) || block.is(Blocks.BEACON) ? WHITE : WARM;
      }
   }

   private static boolean isWindow(BlockState block) {
      return block.getBlock() instanceof IronBarsBlock && !block.is(Blocks.IRON_BARS) || block.is(Blocks.GLASS) || block.is(BlockTags.IMPERMEABLE);
   }

   /** Null if nothing shines there, as in nearly every tile. around: how many blocks of the world lie on each side of the tile. */
   static @Nullable Lamps find(PlantWorld world, int around) {
      int count = world.kindCount();
      byte[] light = new byte[count];
      boolean some = false;

      for (int kind = 2; kind < count; kind++) {
         BlockState block = world.block(kind);
         light[kind] = (byte)light(block);
         some |= light[kind] > 0;
      }

      if (!some) {
         return null;
      }

      Lamps lamps = new Lamps();
      LongArrayList windows = new LongArrayList();
      int size = world.size();

      for (int x = 0; x < size; x++) {
         for (int z = 0; z < size; z++) {
            int column = x * size + z;

            for (int y = world.lowestChange(column); y <= world.highestChange(column); y++) {
               int kind = world.kind(column, y);
               if (kind < 2 || light[kind] == 0) {
                  continue;
               }

               BlockState block = world.block(kind);
               if (light[kind] < 0) {
                  windows.add(pack(x - around, y, z - around, 0, 0, WINDOW));
               } else if (lamps.all.size() < MOST) {
                  lamps.all.add(pack(x - around, y, z - around, light[kind], color(block), block.isSolidRender() ? CUBE : TORCH));
               }
            }
         }
      }

      lamps.light(windows);
      return lamps.all.isEmpty() ? null : lamps;
   }

   /** Adds the windows that are lit from behind by any of the lights so far. */
   private void light(LongArrayList windows) {
      Lamps lamps = this;
      int lights = lamps.all.size();

      for (int i = 0; i < windows.size() && lamps.all.size() < 2 * MOST; i++) {
         long window = windows.getLong(i);
         int best = 0;
         int color = WARM;

         for (int j = 0; j < lights; j++) {
            long lamp = lamps.all.getLong(j);
            int away = Math.abs(x(lamp) - x(window)) + Math.abs(y(lamp) - y(window)) + Math.abs(z(lamp) - z(window));
            if (away <= ROOM && light(lamp) - away > best) {
               best = light(lamp) - away;
               color = color(lamp);
            }
         }

         if (best > 0) {
            lamps.all.add(window | best << 8 | color << 4);
         }
      }
   }

   private static int light(BlockState block) {
      int bright = block.getLightEmission();
      return bright >= LEAST && (block.getFluidState().isEmpty() || block.is(Blocks.LAVA)) ? bright : isWindow(block) ? -1 : 0;
   }

   /** The lights of a real chunk that can be seen from outside or belong to a building, from its corner on. Caves have too many. */
   static LongArrayList of(ChunkAccess chunk, Surface surface) {
      Lamps lamps = new Lamps();
      LongArrayList windows = new LongArrayList();

      for (int i = 0; i < chunk.getSectionsCount(); i++) {
         LevelChunkSection section = chunk.getSection(i);
         if (section.hasOnlyAir() || !section.getStates().maybeHas(block -> light(block) != 0)) {
            continue;
         }

         int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));

         for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
               int column = surface.index(x, z);
               int top = Math.max(surface.ground[column], surface.water[column]);

               for (int y = Math.max(bottom, top - HOUSE); y < bottom + 16; y++) {
                  BlockState block = section.getBlockState(x, y & 15, z);
                  int light = light(block);
                  if (light < 0) {
                     windows.add(pack(x, y, z, 0, 0, WINDOW));
                  } else if (light > 0 && (y >= top || !block.is(Blocks.LAVA)) && lamps.all.size() < MOST) {
                     lamps.all.add(pack(x, y, z, light, color(block), block.isSolidRender() ? CUBE : TORCH));
                  }
               }
            }
         }
      }

      lamps.light(windows);
      return lamps.all;
   }

   /** What is known of real chunks takes the place of what was made there. */
   static @Nullable Lamps join(@Nullable Lamps made, LongPredicate isKnown, LongArrayList known) {
      Lamps lamps = new Lamps();

      for (int i = 0; made != null && i < made.count(); i++) {
         if (!isKnown.test(made.get(i))) {
            lamps.all.add(made.get(i));
         }
      }

      lamps.all.addAll(known);
      return lamps.all.isEmpty() ? null : lamps;
   }

   /** The same lamp seen from another corner. */
   static long move(long lamp, int x, int z) {
      return lamp + ((long)x << 40) + ((long)z << 28);
   }

   int count() {
      return this.all.size();
   }

   long get(int i) {
      return this.all.getLong(i);
   }

   /** The ones that belong to the tile itself, for the card. */
   long[] own(LandTile tile) {
      int blocks = 32 * tile.step;
      return Arrays.stream(this.all.toLongArray())
         .filter(lamp -> x(lamp) >= 0 && z(lamp) >= 0 && x(lamp) < blocks && z(lamp) < blocks)
         .map(lamp -> isLava(tile, lamp) ? lamp & -16L | LAVA : lamp)
         .toArray();
   }

   private static boolean isLava(LandTile tile, long lamp) {
      int i = LandTile.index(x(lamp) / tile.step, z(lamp) / tile.step);
      BlockState wet = tile.wet[i];
      return shape(lamp) == TORCH && color(lamp) == RED && wet != null && wet.is(Blocks.LAVA) && Math.abs(y(lamp) - tile.water[i]) < tile.step;
   }
}
