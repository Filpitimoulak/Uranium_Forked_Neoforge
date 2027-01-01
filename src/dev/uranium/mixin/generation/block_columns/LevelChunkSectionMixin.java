package dev.uranium.mixin.generation.block_columns;

import dev.uranium.compat.StandsInFor;
import dev.uranium.generation.surface.FillableSection;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@StandsInFor("net.minecraft.world.level.chunk.LevelChunkSection.setBlockState")
@Mixin(LevelChunkSection.class)
abstract class LevelChunkSectionMixin implements FillableSection {
   @Shadow
   @Final
   private PalettedContainer<BlockState> states;
   @Shadow
   private short nonEmptyBlockCount;
   @Shadow
   private short fluidCount;
   @Shadow
   private short tickingBlockCount;
   @Shadow
   private short tickingFluidCount;
   @Unique
   private boolean uranium$filled;

   @Shadow
   public abstract void recalcBlockCounts();

   @Override
   public void uranium$finish() {
      if (this.uranium$filled) {
         this.uranium$filled = false;
         this.recalcBlockCounts();
      }
   }

   @Override
   public void uranium$fill(int x, int top, int bottom, int z, BlockState block) {
      this.uranium$filled = true;
      int id = this.states.data.palette().idFor(block, this.states);
      BitStorage storage = this.states.data.storage();
      Palette<BlockState> palette = this.states.data.palette();
      int column = z << 4 | x;
      int last = -1;
      int same = 0;
      if (storage.getBits() == 4) {
         long[] data = storage.getRaw();
         int shift = x << 2;
         long mask = 15L << shift;
         long value = (long)id << shift;

         for (int y = top; y >= bottom; y--) {
            int cell = y << 4 | z;
            long old = data[cell];
            data[cell] = old & ~mask | value;
            int before = (int)(old >>> shift) & 15;
            if (before != last) {
               this.uranium$count(palette, last, -same);
               last = before;
               same = 0;
            }

            same++;
         }
      } else {
         for (int y = top; y >= bottom; y--) {
            int before = storage.getAndSet(y << 8 | column, id);
            if (before != last) {
               this.uranium$count(palette, last, -same);
               last = before;
               same = 0;
            }

            same++;
         }
      }

      this.uranium$count(palette, last, -same);
      this.uranium$count(block, top - bottom + 1);
   }

   @Unique
   private void uranium$count(Palette<BlockState> palette, int id, int blocks) {
      if (blocks != 0) {
         this.uranium$count(palette.valueFor(id), blocks);
      }
   }

   @Unique
   private void uranium$count(BlockState block, int blocks) {
      // isEmpty and not isAir, as NeoForge's setBlockState counts: a mod's own kind of air may say that it is not empty, and then it counts.
      if (!block.isEmpty()) {
         this.nonEmptyBlockCount += (short)blocks;
         if (block.isRandomlyTicking()) {
            this.tickingBlockCount += (short)blocks;
         }

         if (!block.getFluidState().isEmpty()) {
            this.fluidCount += (short)blocks;
            if (block.getFluidState().isRandomlyTicking()) {
               this.tickingFluidCount += (short)blocks;
            }
         }
      }
   }
}
