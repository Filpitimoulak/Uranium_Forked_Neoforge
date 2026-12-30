package dev.uranium.client.particle;

import dev.uranium.client.mixin.particles.places.LegacyRandomSourceAccessor;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.jspecify.annotations.Nullable;

/**
 * ClientLevel.animateTick: 1,334 random places around the player in every tick. Most are air or plain blocks where nothing can happen. Those are only
 * looked at. For every other place the random numbers go back to where they were and the game does all of it itself, so numbers, places and particles
 * are the same.
 */
public final class ParticlePlaces {
   private static final int TIMES = 667;
   /** The farthest a place can be away: nextInt(32) - nextInt(32). */
   private static final int REACH = 31;
   /** As many chunks or sections as 63 blocks can touch. */
   private static final int SPAN = 5;
   private static final long MASK = (1L << 48) - 1L;
   // The six next numbers all follow from the same one, so the processor can work them out side by side.
   private static final long[] FACTORS = new long[6];
   private static final long[] SUMS = new long[6];
   private static final long F1;
   private static final long F2;
   private static final long F3;
   private static final long F4;
   private static final long F5;
   private static final long F6;
   private static final long S1;
   private static final long S2;
   private static final long S3;
   private static final long S4;
   private static final long S5;
   private static final long S6;
   private static final byte UNKNOWN = 0;
   private static final byte NOTHING_FLOATS = 1;
   private static final byte SOMETHING_FLOATS = 2;
   private static final ClassValue<Boolean> PLAIN = new ClassValue<>() {
      @Override
      protected Boolean computeValue(Class<?> kind) {
         try {
            return kind.getMethod("animateTick", BlockState.class, Level.class, BlockPos.class, RandomSource.class).getDeclaringClass() == Block.class;
         } catch (NoSuchMethodException | LinkageError e) {
            return false;
         }
      }
   };
   private final ClientLevel level;
   private final LevelChunk[] chunks = new LevelChunk[SPAN * SPAN];
   private final byte[] floats = new byte[SPAN * SPAN * SPAN];
   private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
   private int minChunkX;
   private int minChunkZ;
   private int minSectionY;
   private boolean floatsEverywhere;

   static {
      long factor = 1L;
      long sum = 0L;

      for (int i = 0; i < 6; i++) {
         factor = factor * 25214903917L & MASK;
         sum = sum * 25214903917L + 11L & MASK;
         FACTORS[i] = factor;
         SUMS[i] = sum;
      }

      F1 = FACTORS[0];
      F2 = FACTORS[1];
      F3 = FACTORS[2];
      F4 = FACTORS[3];
      F5 = FACTORS[4];
      F6 = FACTORS[5];
      S1 = SUMS[0];
      S2 = SUMS[1];
      S3 = SUMS[2];
      S4 = SUMS[3];
      S5 = SUMS[4];
      S6 = SUMS[5];
   }

   public ParticlePlaces(ClientLevel level) {
      this.level = level;
   }

   /** A mod may have put other random numbers into the level. */
   public static boolean canLookAt(ClientLevel level) {
      return level.getRandom().getClass() == LegacyRandomSource.class && level.environmentAttributes() instanceof FloatingParticles;
   }

   /** {@code blockRandom} is for the blocks, {@code marked} is the one in the player's hand that shows itself, like a barrier. */
   public void look(int x, int y, int z, RandomSource blockRandom, @Nullable Block marked) {
      AtomicLong seed = ((LegacyRandomSourceAccessor)this.level.getRandom()).uranium$seed();
      this.minChunkX = x - REACH >> 4;
      this.minChunkZ = z - REACH >> 4;
      this.minSectionY = y - REACH >> 4;
      this.floatsEverywhere = !((FloatingParticles)this.level.environmentAttributes()).uranium$onlyBiomesDecide()
         || !this.level.environmentAttributes().getDimensionValue(EnvironmentAttributes.AMBIENT_PARTICLES).isEmpty();
      Arrays.fill(this.floats, UNKNOWN);

      try {
         long now = seed.get();

         for (int i = 0; i < 2 * TIMES; i++) {
            // The game takes turns: 16 blocks around the player, then 32. A power of two takes the highest bits of the number.
            int shift = 44 - (i & 1);
            int placeX = x + (int)((now * F1 + S1 & MASK) >>> shift) - (int)((now * F2 + S2 & MASK) >>> shift);
            int placeY = y + (int)((now * F3 + S3 & MASK) >>> shift) - (int)((now * F4 + S4 & MASK) >>> shift);
            long after = now * F6 + S6 & MASK;
            int placeZ = z + (int)((now * F5 + S5 & MASK) >>> shift) - (int)(after >>> shift);
            if (this.isNothing(placeX, placeY, placeZ, marked)) {
               now = after;
            } else {
               seed.set(now);
               this.level.doAnimateTick(x, y, z, 16 << (i & 1), blockRandom, marked, this.pos);
               now = seed.get();
            }
         }

         seed.set(now);
      } finally {
         Arrays.fill(this.chunks, null);
      }
   }

   private boolean isNothing(int x, int y, int z, @Nullable Block marked) {
      int column = ((z >> 4) - this.minChunkZ) * SPAN + (x >> 4) - this.minChunkX;
      LevelChunk chunk = this.chunks[column];
      if (chunk == null) {
         chunk = this.level.getChunk(x >> 4, z >> 4);
         this.chunks[column] = chunk;
      }

      if (chunk.getClass() != LevelChunk.class) {
         return false;
      }

      LevelChunkSection[] sections = chunk.getSections();
      int section = chunk.getSectionIndex(y);
      if (section >= 0 && section < sections.length && !sections[section].hasOnlyAir()) {
         BlockState state = sections[section].getBlockState(x & 15, y & 15, z & 15);
         Block block = state.getBlock();
         if (block == marked || !state.getFluidState().isEmpty() || !PLAIN.get(block.getClass())) {
            return false;
         }

         if (!this.somethingFloats(sections, section, column, y)) {
            return true;
         }

         return state.isCollisionShapeFullBlock(this.level, this.pos.set(x, y, z));
      }

      return !this.somethingFloats(sections, Math.clamp(section, 0, sections.length - 1), column, y);
   }

   /** Whether a biome in this section has particles in its air, like the ash and the spores of the Nether. */
   private boolean somethingFloats(LevelChunkSection[] sections, int section, int column, int y) {
      if (this.floatsEverywhere) {
         return true;
      }

      int place = ((y >> 4) - this.minSectionY) * SPAN * SPAN + column;
      byte known = this.floats[place];
      if (known == UNKNOWN) {
         known = sections[section].getBiomes().maybeHas(ParticlePlaces::hasFloating) ? SOMETHING_FLOATS : NOTHING_FLOATS;
         this.floats[place] = known;
      }

      return known == SOMETHING_FLOATS;
   }

   private static boolean hasFloating(Holder<Biome> biome) {
      return biome.value().getAttributes().contains(EnvironmentAttributes.AMBIENT_PARTICLES);
   }
}
