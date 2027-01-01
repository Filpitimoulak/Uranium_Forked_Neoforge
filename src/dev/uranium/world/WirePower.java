package dev.uranium.world;

import dev.uranium.loader.NeoforgeSpecific;
import it.unimi.dsi.fastutil.HashCommon;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/**
 * How strong a redstone wire has to be. The game reads some thirty blocks for that, many of them two or three times and each through the world, the chunk and its section.
 * Here every block is read once and straight from its section. The questions to the blocks, their order and the sums are the game's; an answer is only kept until any block of the level changes, and not beyond the tick.
 */
public final class WirePower {
   /** Only a measurement in one game changes it, between two ticks. */
   private static boolean on = true;

   public static void use(boolean on) {
      WirePower.on = on;
   }

   public static boolean used() {
      return on;
   }

   private static final ThreadLocal<WirePower> OWN = ThreadLocal.withInitial(WirePower::new);
   private static final Direction[] ALL = Direction.values();
   /** As SignalGetter.getDirectSignalTo asks them. */
   private static final Direction[] DIRECT = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final int FAR = 29999900;
   /** Two blocks to each side. */
   private final @Nullable BlockState[] blocks = new BlockState[125];
   private boolean busy;
   private @Nullable Level level;
   private @Nullable Kept kept;
   private @Nullable LevelChunk chunk;
   private int chunkX;
   private int chunkZ;
   private int x;
   private int y;
   private int z;

   /** Turns off for a moment that wires give power, as RedstoneWireBlock.getBlockSignal does. */
   public interface Wire {
      void uranium$givePower(boolean on);
   }

   private boolean lasting;

   /** On every level of the server: what wires were told since a block last changed. A wire is often asked several times in one row of updates. */
   public static final class Kept {
      private static final int PLACES = 4096;
      private final long[] wires = new long[PLACES];
      private final long[] since = new long[PLACES];
      private final byte[] powers = new byte[PLACES];
      private long changes = 1L;
      private int tick;

      public void blockChanges() {
         this.changes++;
      }

      private void in(int tick) {
         if (this.tick != tick) {
            this.tick = tick;
            this.changes++;
         }
      }
   }

   public interface Keeps {
      Kept uranium$wires();
   }

   private WirePower() {
   }

   /** -1: the game has to do it. */
   public static int of(Level level, BlockPos pos, RedstoneWireBlock wire) {
      // A mod's wire or level may answer in its own way, in a method it overrides. Only the game does ask those.
      if (!on || wire.getClass() != RedstoneWireBlock.class || level.getClass() != ServerLevel.class || Math.abs(pos.getX()) > FAR || Math.abs(pos.getZ()) > FAR) {
         return -1;
      }

      Kept kept = null;
      long key = 0L;
      int place = 0;
      if (wire == Blocks.REDSTONE_WIRE && level instanceof ServerLevel server && server.getServer().isSameThread()) {
         kept = ((Keeps)server).uranium$wires();
         kept.in(server.getServer().getTickCount());
         key = pos.asLong();
         place = (int)HashCommon.mix(key) & Kept.PLACES - 1;
         if (kept.since[place] == kept.changes && kept.wires[place] == key) {
            return kept.powers[place];
         }
      }

      WirePower own = OWN.get();
      if (own.busy) {
         return -1;
      }

      own.busy = true;
      own.lasting = true;
      own.level = level;
      own.kept = kept;
      own.x = pos.getX();
      own.y = pos.getY();
      own.z = pos.getZ();

      // Reading a block may load its chunk, and until that is there the server does other things, which may change blocks.
      long changes = kept == null ? 0L : kept.changes;

      try {
         int power = own.work(wire);
         if (kept != null && own.lasting) {
            kept.wires[place] = key;
            kept.since[place] = changes;
            kept.powers[place] = (byte)power;
         }

         return power;
      } finally {
         Arrays.fill(own.blocks, null);
         own.level = null;
         own.kept = null;
         own.chunk = null;
         own.busy = false;
      }
   }

   /** The game's own blocks without a block entity say by their state alone how much power they give. Comparators, chests and blocks of mods may change it without a new state. */
   private static final ClassValue<Boolean> GAMES_OWN = new ClassValue<>() {
      @Override
      protected Boolean computeValue(Class<?> type) {
         return type.getName().startsWith("net.minecraft.");
      }
   };

   private int work(RedstoneWireBlock wire) {
      int signal = 0;
      ((Wire)wire).uranium$givePower(false);

      try {
         for (Direction direction : ALL) {
            signal = Math.max(signal, this.signal(direction.getStepX(), direction.getStepY(), direction.getStepZ(), direction));
            if (signal >= 15) {
               return 15;
            }
         }
      } finally {
         ((Wire)wire).uranium$givePower(true);
      }

      return Math.max(signal, this.fromWires(wire));
   }

   private int signal(int dx, int dy, int dz, Direction direction) {
      BlockState state = this.at(dx, dy, dz);
      if (state == AIR) {
         return 0;
      }

      BlockPos pos = this.pos(dx, dy, dz);
      int signal = state.getSignal(this.level, pos, direction);
      if (signal < 15 && NeoforgeSpecific.handsPowerOn(state, this.level, pos, direction)) {
         for (Direction side : DIRECT) {
            int x = dx + side.getStepX();
            int y = dy + side.getStepY();
            int z = dz + side.getStepZ();
            BlockState next = this.at(x, y, z);
            if (next != AIR) {
               signal = Math.max(signal, next.getDirectSignal(this.level, this.pos(x, y, z), side));
               if (signal >= 15) {
                  break;
               }
            }
         }
      }

      return signal;
   }

   private int fromWires(RedstoneWireBlock wire) {
      int power = 0;

      for (Direction direction : Direction.Plane.HORIZONTAL) {
         int dx = direction.getStepX();
         int dz = direction.getStepZ();
         BlockState beside = this.at(dx, 0, dz);
         power = Math.max(power, power(wire, beside));
         if (this.conducts(beside, dx, 0, dz)) {
            if (!this.conducts(this.at(0, 1, 0), 0, 1, 0)) {
               power = Math.max(power, power(wire, this.at(dx, 1, dz)));
            }
         } else {
            power = Math.max(power, power(wire, this.at(dx, -1, dz)));
         }
      }

      return Math.max(0, power - 1);
   }

   private boolean conducts(BlockState state, int dx, int dy, int dz) {
      return state != AIR && state.isRedstoneConductor(this.level, this.pos(dx, dy, dz));
   }

   private static int power(Block wire, BlockState state) {
      return state.is(wire) ? state.getValue(RedstoneWireBlock.POWER) : 0;
   }

   private BlockPos pos(int dx, int dy, int dz) {
      return new BlockPos(this.x + dx, this.y + dy, this.z + dz);
   }

   private BlockState at(int dx, int dy, int dz) {
      int at = (dy + 2) * 25 + (dz + 2) * 5 + dx + 2;
      BlockState state = this.blocks[at];
      if (state == null) {
         state = this.blocks[at] = this.read(this.x + dx, this.y + dy, this.z + dz);
         if (this.lasting && (state.hasBlockEntity() || !GAMES_OWN.get(state.getBlock().getClass()))) {
            this.lasting = false;
         }
      }

      return state;
   }

   private BlockState read(int x, int y, int z) {
      int chunkX = SectionPos.blockToSectionCoord(x);
      int chunkZ = SectionPos.blockToSectionCoord(z);
      LevelChunk chunk = this.chunk;
      if (this.level.isOutsideBuildHeight(y)) {
         return Blocks.VOID_AIR.defaultBlockState();
      }

      if (chunk == null || this.chunkX != chunkX || this.chunkZ != chunkZ) {
         long changes = this.kept == null ? 0L : this.kept.changes;
         chunk = this.chunk = this.level.getChunk(chunkX, chunkZ);
         if (this.kept == null || this.kept.changes != changes) {
            // Blocks changed while the chunk was loaded. The game would read them again.
            Arrays.fill(this.blocks, null);
         }

         this.chunkX = chunkX;
         this.chunkZ = chunkZ;
      }

      LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
      return section.hasOnlyAir() ? AIR : section.getBlockState(x & 15, y & 15, z & 15);
   }
}
