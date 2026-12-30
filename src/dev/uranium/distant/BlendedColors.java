package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Blended Colors: the colors of water, grass and leaves flow into each other where two biomes meet, as they do in real chunks (Biome Blend). Every block has
 * the mean of the blocks around it there, and a wide column the mean of all of its blocks. This is one tile of it.
 */
public final class BlendedColors {
   public static final String NAME = "distant.blended_colors";
   /** What players get who never chose. */
   public static final boolean USUALLY_ON = true;
   /** Columns of 32 blocks. Beyond that a border is a line too thin to see, and every step of it costs rectangles. */
   public static final int LAST = 5;
   private static final int UNKNOWN = 0;
   private static final int NEVER_MIXED = -1;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);
   /** The player's Biome Blend: this many blocks to each side. */
   private static volatile int blocks = 2;
   private final LandTile tile;
   private final int radius;
   private final int reach;
   /** By the distance in columns: how many pairs of a block here and a block that counts for it lie that far from each other. */
   private final int[] weights;
   private final Biome[] biomes = new Biome[1156];
   private final boolean[] mixed = new boolean[1156];
   private final Map<ColorResolver, int[]> known = new IdentityHashMap<>(4);

   private BlendedColors(LandTile tile, int blocks) {
      this.tile = tile;
      this.radius = tile.step < 4 ? blocks : Math.max(blocks, tile.step);
      this.weights = weights(tile.step, this.radius);
      this.reach = this.weights.length - 1;
   }

   public static boolean isOn() {
      return on;
   }

   /** Only for land that is made from now on. */
   public static void use(boolean on) {
      BlendedColors.on = on;
   }

   public static void setBlocks(int blocks) {
      BlendedColors.blocks = blocks;
   }

   /** What land of this level is made with now, 0 for the plain color of each column's biome. */
   public static int now(int level) {
      return on && level <= LAST ? blocks : 0;
   }

   /** What this tile was made with, or that it looks the same either way. */
   public static int madeWith(LandTile tile) {
      return hasSeveral(tile) ? tile.blend : NEVER_MIXED;
   }

   /** Whether land made with this has to be made anew. */
   public static boolean isOld(int madeWith, int level) {
      return madeWith != NEVER_MIXED && madeWith != now(level);
   }

   /** Null if there is nothing to mix, as in most tiles. */
   public static @Nullable BlendedColors of(LandTile tile) {
      if (tile.blend == 0 || !hasSeveral(tile)) {
         return null;
      }

      BlendedColors colors = new BlendedColors(tile, tile.blend);
      return colors.look() ? colors : null;
   }

   /** Whether there is anything to mix, switched on or not. */
   private static boolean hasSeveral(LandTile tile) {
      Holder<Biome> first = null;

      for (int i = 0; i < 1156; i++) {
         Holder<Biome> biome = tile.biome[i];
         Holder<Biome> shown = tile.shown == null || tile.seen[i] ? null : tile.shown[i];
         if (biome != null) {
            first = first == null ? biome : first;
            if (biome != first || shown != null && shown != first) {
               return true;
            }
         }
      }

      return false;
   }

   static int[] weights(int step, int radius) {
      int[] weights = new int[(radius + step - 1) / step + 1];

      for (int block = 0; block < step; block++) {
         for (int other = block - radius; other <= block + radius; other++) {
            if (other >= 0) {
               weights[other / step]++;
            }
         }
      }

      return weights;
   }

   private boolean look() {
      Biome first = null;
      boolean several = false;

      for (int i = 0; i < 1156; i++) {
         Holder<Biome> biome = this.tile.shown == null || this.tile.shown[i] == null || this.tile.seen[i] ? this.tile.biome[i] : this.tile.shown[i];
         if (biome != null) {
            this.biomes[i] = biome.value();
            first = first == null ? this.biomes[i] : first;
            several |= this.biomes[i] != first;
         }
      }

      for (int x = 0; x < 32 && several; x++) {
         for (int z = 0; z < 32; z++) {
            int i = LandTile.index(x, z);
            int wideX = this.reach(x);
            int wideZ = this.reach(z);
            // The first test is for land that shows another biome than the one its plants grow by.
            boolean mixed = this.tile.biome[i] != null && this.biomes[i] != this.tile.biome[i].value();

            for (int dx = -wideX; dx <= wideX && !mixed; dx++) {
               for (int dz = -wideZ; dz <= wideZ && !mixed; dz++) {
                  Biome biome = this.biomes[i + dx * 34 + dz];
                  mixed = biome != null && biome != this.biomes[i];
               }
            }

            this.mixed[i] = mixed;
         }
      }

      return several;
   }

   /** The tile knows one column beyond its border. Closer to it, less counts on both sides, so that the tile beside it comes to the same color. */
   private int reach(int place) {
      return Math.min(this.reach, 1 + Math.min(place, 31 - place));
   }

   private int column(int blockX, int blockZ) {
      int x = Math.floorDiv(blockX - this.tile.x, this.tile.step);
      int z = Math.floorDiv(blockZ - this.tile.z, this.tile.step);
      return x < 0 || z < 0 || x > 31 || z > 31 ? -1 : LandTile.index(x, z);
   }

   /** Whether the color there isn't simply that of its biome. */
   public boolean isMixed(int blockX, int blockZ) {
      int i = this.column(blockX, blockZ);
      return i >= 0 && this.mixed[i];
   }

   /** Only where isMixed is true. */
   public int color(ColorResolver colors, int blockX, int blockZ) {
      int[] known = this.known.computeIfAbsent(colors, any -> new int[1156]);
      int i = this.column(blockX, blockZ);
      if (known[i] == UNKNOWN) {
         known[i] = this.mean(colors, blockX, blockZ, i);
      }

      return known[i];
   }

   private int mean(ColorResolver colors, int blockX, int blockZ, int i) {
      int wideX = this.reach(i / 34 - 1);
      int wideZ = this.reach(i % 34 - 1);
      long red = 0L;
      long green = 0L;
      long blue = 0L;
      long all = 0L;

      for (int dx = -wideX; dx <= wideX; dx++) {
         for (int dz = -wideZ; dz <= wideZ; dz++) {
            Biome biome = this.biomes[i + dx * 34 + dz];
            if (biome != null) {
               int color = colors.getColor(biome, blockX + dx * this.tile.step, blockZ + dz * this.tile.step);
               long weight = (long)this.weights[Math.abs(dx)] * this.weights[Math.abs(dz)];
               red += ARGB.red(color) * weight;
               green += ARGB.green(color) * weight;
               blue += ARGB.blue(color) * weight;
               all += weight;
            }
         }
      }

      return ARGB.color((int)(red / all), (int)(green / all), (int)(blue / all));
   }
}
