package dev.uranium.client.mesh;

import com.mojang.blaze3d.vertex.QuadInstance;
import dev.uranium.compat.Additions;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.NoSuchElementException;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.BitStorage;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.LightCoordsUtil.BrightnessGetter;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainer.Data;
import org.jspecify.annotations.Nullable;

public final class MeshSnapshot implements BrightnessGetter {
   private static final ThreadLocal<MeshSnapshot> PER_THREAD = ThreadLocal.withInitial(MeshSnapshot::new);
   private static final int SIZE = 16;
   private static final int ROW_MASK = 65535;
   private static final int BORDER = 2;
   private static final int SPAN = 20;
   private static final int STRIDE_Y = 20;
   private static final int STRIDE_Z = 400;
   private static final int VOLUME = 8000;
   private static final int ORIGIN = 842;
   private static final int NO_LIGHT = Integer.MAX_VALUE;
   private static final int MAX_LOCAL_PALETTE_BITS = 8;
   private static final boolean MORE_LIGHT = Additions.byOthers(BrightnessGetter.class);
   private static final DataLayer ASK = new DataLayer(0);
   private static final int TINTS = 8;
   public static final int NO_TINT = -1;
   private final @Nullable BlockState[] states = new BlockState[8000];
   private final int[] light = new int[8000];
   private final @Nullable DataLayer[] skyLayers = new DataLayer[27];
   private final @Nullable DataLayer[] blockLayers = new DataLayer[27];
   private static final int KNOWN = 1;
   private static final int LETS_LIGHT_THROUGH = 2;
   private static final int SOLID = 4;
   private final byte[] flags = new byte[8000];
   final int[] coords = new int[8000];
   final float[] shade = new float[8000];
   private final MutableBlockPos scratchPos = new MutableBlockPos();
   private final int[] unpacked = new int[4096];
   private final @Nullable BlockState[] paletteStates = new BlockState[256];
   private final int[] paletteFlags = new int[256];
   private final int[] solidRows = new int[256];
   private final int[] buriableRows = new int[256];
   private final int[] visitRows = new int[256];
   private final int[][] tintLayers = new int[128][];
   private final @Nullable ColorResolver[] tints = new ColorResolver[8];
   private final FabricBlocks fabricBlocks = new FabricBlocks(this);
   private @Nullable RenderSectionRegion region;
   private int minX;
   private int minY;
   private int minZ;

   private MeshSnapshot() {
   }

   public static Iterable<BlockPos> begin(RenderSectionRegion region, BlockPos origin, BlockStateModelSet models, VisGraph visGraph, boolean skipBuried) {
      SectionCopy center = region.getSection(origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4);
      if (center.section == null) {
         return Collections.emptyList();
      }

      MeshSnapshot snapshot = PER_THREAD.get();
      snapshot.attach(region, origin);
      snapshot.decode(center.section, models);
      if (skipBuried) {
         snapshot.findBuried(origin, visGraph);
      }

      return () -> snapshot.new Positions(origin);
   }

   public static void end(RenderSectionRegion region) {
      SnapshotRegion holder = (SnapshotRegion)region;
      MeshSnapshot snapshot = holder.uranium$snapshot();
      if (snapshot != null) {
         holder.uranium$setSnapshot(null);
         snapshot.region = null;
      }
   }

   public FabricBlocks fabricBlocks() {
      return this.fabricBlocks;
   }

   private void attach(RenderSectionRegion region, BlockPos origin) {
      Arrays.fill(this.states, null);
      Arrays.fill(this.light, Integer.MAX_VALUE);
      Arrays.fill(this.skyLayers, null);
      Arrays.fill(this.blockLayers, null);
      Arrays.fill(this.flags, (byte)0);
      Arrays.fill(this.shade, Float.NaN);
      Arrays.fill(this.tintLayers, null);
      Arrays.fill(this.tints, null);
      this.region = region;
      this.minX = origin.getX() - 2;
      this.minY = origin.getY() - 2;
      this.minZ = origin.getZ() - 2;
      ((SnapshotRegion)region).uranium$setSnapshot(this);
   }

   private void decode(PalettedContainer<BlockState> section, BlockStateModelSet models) {
      Data<BlockState> data = section.data;
      BitStorage storage = data.storage();
      Palette<BlockState> palette = data.palette();
      boolean local = storage.getBits() <= 8;
      storage.unpack(this.unpacked);
      if (local) {
         Arrays.fill(this.paletteStates, null);
      }

      int row = 0;

      for (int z = 0; z < 16; z++) {
         for (int y = 0; y < 16; row++) {
            int from = y << 8 | z << 4;
            int to = 842 + y * 20 + z * 400;
            int present = 0;
            int solid = 0;
            int buriable = 0;

            for (int x = 0; x < 16; x++) {
               int id = this.unpacked[from + x];
               BlockState state;
               int flags;
               if (local) {
                  state = this.paletteStates[id];
                  if (state == null) {
                     state = palette.valueFor(id);
                     this.paletteStates[id] = state;
                     this.paletteFlags[id] = StateFlags.of(state, models);
                  }

                  flags = this.paletteFlags[id];
               } else {
                  state = palette.valueFor(id);
                  flags = StateFlags.of(state, models);
               }

               this.states[to + x] = state;
               present |= (~flags & 1) << x;
               solid |= (flags & 2) >> 1 << x;
               buriable |= (flags & 4) >> 2 << x;
            }

            this.visitRows[row] = present;
            this.solidRows[row] = solid;
            this.buriableRows[row] = buriable;
            y++;
         }
      }
   }

   private void findBuried(BlockPos origin, VisGraph visGraph) {
      MutableBlockPos pos = new MutableBlockPos();
      int row = 0;

      for (int z = 0; z < 16; z++) {
         for (int y = 0; y < 16; row++) {
            int buried = this.buriableRows[row];
            if (buried != 0) {
               int solid = this.solidRows[row];
               int cell = 842 + y * 20 + z * 400;
               buried &= solid << 1 | ((buried & 1) != 0 && this.isSolid(cell - 1) ? 1 : 0);
               buried &= solid >> 1 | ((buried & 32768) != 0 && this.isSolid(cell + 16) ? 32768 : 0);
               buried &= y > 0 ? this.solidRows[row - 1] : this.solidAmong(buried, cell - 20);
               buried &= y < 15 ? this.solidRows[row + 1] : this.solidAmong(buried, cell + 20);
               buried &= z > 0 ? this.solidRows[row - 16] : this.solidAmong(buried, cell - 400);
               buried &= z < 15 ? this.solidRows[row + 16] : this.solidAmong(buried, cell + 400);
               this.visitRows[row] = this.visitRows[row] & ~buried;

               for (int left = buried & 65535; left != 0; left &= left - 1) {
                  visGraph.setOpaque(pos.set(origin.getX() + Integer.numberOfTrailingZeros(left), origin.getY() + y, origin.getZ() + z));
               }
            }

            y++;
         }
      }
   }

   private int solidAmong(int candidates, int cell) {
      int solid = 0;

      for (int left = candidates & 65535; left != 0; left &= left - 1) {
         int x = Integer.numberOfTrailingZeros(left);
         if (this.isSolid(cell + x)) {
            solid |= 1 << x;
         }
      }

      return solid;
   }

   private boolean isSolid(int cell) {
      return this.stateAt(cell).isSolidRender();
   }

   BlockState stateAt(int cell) {
      BlockState state = this.states[cell];
      return state != null ? state : this.load(cell);
   }

   private BlockState load(int cell) {
      int x = this.minX + cell % 20;
      int y = this.minY + cell / 20 % 20;
      int z = this.minZ + cell / 400;
      PalettedContainer<BlockState> section = this.region.getSection(x >> 4, y >> 4, z >> 4).section;
      BlockState state = section == null ? Blocks.AIR.defaultBlockState() : section.get(x & 15, y & 15, z & 15);
      this.states[cell] = state;
      return state;
   }

   private int cellOf(BlockPos pos) {
      int x = pos.getX() - this.minX;
      int y = pos.getY() - this.minY;
      int z = pos.getZ() - this.minZ;
      return Integer.compareUnsigned(x, 20) < 0 && Integer.compareUnsigned(y, 20) < 0 && Integer.compareUnsigned(z, 20) < 0 ? x + y * 20 + z * 400 : -1;
   }

   int cellInSection(BlockPos pos) {
      int x = pos.getX() - this.minX - 2;
      int y = pos.getY() - this.minY - 2;
      int z = pos.getZ() - this.minZ - 2;
      return (x | y | z) >>> 4 != 0 ? -1 : 842 + x + y * 20 + z * 400;
   }

   public @Nullable BlockState getBlockState(BlockPos pos) {
      int cell = this.cellOf(pos);
      return cell < 0 ? null : this.stateAt(cell);
   }

   @Override
   public int packedBrightness(BlockAndLightGetter level, BlockPos pos) {
      int cell = this.cellOf(pos);
      if (cell < 0) {
         return DEFAULT.packedBrightness(level, pos);
      }

      int value = this.light[cell];
      if (value == Integer.MAX_VALUE) {
         value = this.readLight(cell, level, pos);
         this.light[cell] = value;
      }

      return value;
   }

   private int readLight(int cell, BlockAndLightGetter level, BlockPos pos) {
      if (MORE_LIGHT) {
         return DEFAULT.packedBrightness(level, pos);
      }

      int section = (cell % 20 + 14 >> 4) + (cell / 20 % 20 + 14 >> 4) * 3 + (cell / 400 + 14 >> 4) * 9;
      DataLayer sky = this.skyLayers[section];
      if (sky == null) {
         sky = this.skyLayers[section] = this.findLight(LightLayer.SKY, pos);
      }

      DataLayer block = this.blockLayers[section];
      if (block == null) {
         block = this.blockLayers[section] = this.findLight(LightLayer.BLOCK, pos);
      }

      if (sky != ASK && block != ASK) {
         int x = pos.getX() & 15;
         int y = pos.getY() & 15;
         int z = pos.getZ() & 15;
         return LightCoordsUtil.pack(block.get(x, y, z), sky.get(x, y, z));
      } else {
         return DEFAULT.packedBrightness(level, pos);
      }
   }

   private DataLayer findLight(LightLayer kind, BlockPos pos) {
      DataLayer layer = LightLayers.find(this.region.getLightEngine().getLayerListener(kind), pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
      return layer != null ? layer : ASK;
   }

   static int step(Direction direction) {
      return direction.getStepX() + direction.getStepY() * 20 + direction.getStepZ() * 400;
   }

   int look(int cell) {
      if (this.flags[cell] == 0) {
         this.lookCloser(cell);
      }

      return cell;
   }

   private void lookCloser(int cell) {
      BlockState state = this.stateAt(cell);
      BlockPos pos = this.scratchPos.set(this.minX + cell % 20, this.minY + cell / 20 % 20, this.minZ + cell / 400);
      this.coords[cell] = LightCoordsUtil.getLightCoords(this, this.region, state, pos);
      if (Float.isNaN(this.shade[cell])) {
         this.shade[cell] = state.getShadeBrightness(this.region, pos);
      }

      this.flags[cell] = (byte)(1 | (state.isLightPermeable() ? 2 : 0) | (state.isSolidRender() ? 4 : 0));
   }

   boolean letsLightThrough(int cell) {
      return (this.flags[this.look(cell)] & 2) != 0;
   }

   boolean isSolidCell(int cell) {
      return (this.flags[this.look(cell)] & 4) != 0;
   }

   public boolean smoothLight(BlockState state, BlockPos pos, BakedQuad quad, QuadInstance out) {
      int cell = this.cellInSection(pos);
      if (cell >= 0 && this.stateAt(cell) == state) {
         QuadShape shape = QuadShape.of(quad);
         SmoothLight.light(this, cell, quad.direction(), shape, shape.outside(state, this.region, pos), out);
         return true;
      } else {
         return false;
      }
   }

   public float shadeBrightness(BlockState state, RenderSectionRegion level, BlockPos pos) {
      int cell = this.cellOf(pos);
      if (cell < 0) {
         return state.getShadeBrightness(level, pos);
      }

      float value = this.shade[cell];
      if (Float.isNaN(value)) {
         value = state.getShadeBrightness(level, pos);
         this.shade[cell] = value;
      }

      return value;
   }

   public int tint(ClientLevel level, BlockPos pos, ColorResolver resolver) {
      int x = pos.getX() - this.minX - 2;
      int y = pos.getY() - this.minY - 2;
      int z = pos.getZ() - this.minZ - 2;
      if ((x | y | z) >>> 4 != 0) {
         return -1;
      }

      int tint = 0;

      while (this.tints[tint] != resolver) {
         if (this.tints[tint] == null) {
            this.tints[tint] = resolver;
            break;
         }

         if (++tint == 8) {
            return -1;
         }
      }

      int[] layer = this.tintLayers[tint << 4 | y];
      if (layer == null) {
         if (!(level.tintCaches.get(resolver) instanceof TintLayers cache)) {
            return -1;
         }

         layer = cache.uranium$layerAt(pos);
         this.tintLayers[tint << 4 | y] = layer;
      }

      return layer[z << 4 | x];
   }

   private final class Positions implements Iterator<BlockPos> {
      private final BlockPos origin;
      private final MutableBlockPos pos = new MutableBlockPos();
      private int row;
      private int left;

      private Positions(BlockPos origin) {
         this.origin = origin;
         this.left = MeshSnapshot.this.visitRows[0];
         this.skipEmptyRows();
      }

      private void skipEmptyRows() {
         while (this.left == 0 && ++this.row < 256) {
            this.left = MeshSnapshot.this.visitRows[this.row];
         }
      }

      @Override
      public boolean hasNext() {
         return this.left != 0;
      }

      public BlockPos next() {
         if (this.left == 0) {
            throw new NoSuchElementException();
         }

         int x = Integer.numberOfTrailingZeros(this.left);
         this.pos.set(this.origin.getX() + x, this.origin.getY() + (this.row & 15), this.origin.getZ() + (this.row >> 4));
         this.left = this.left & this.left - 1;
         if (this.left == 0) {
            this.skipEmptyRows();
         }

         return this.pos;
      }
   }

   public interface SkipsBuriedBlocks {
   }
}
