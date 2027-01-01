package dev.uranium.loader;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where NeoForge has changed the game, here as the game itself does it. src-neoforge holds the same class for NeoForge.
 * Not in Loader, because that is needed before mixins work, and then no class of the game may be loaded yet. What only the client has is in
 * ClientNeoforgeSpecific.
 */
public final class NeoforgeSpecific {
   private NeoforgeSpecific() {
   }

   /** The mob a part of a mob with many parts belongs to, one of those from Level.dragonParts(). */
   public static Entity partParent(Entity part) {
      return ((EnderDragonPart) part).parentMob;
   }

   /** Whether a block hands on the strong power its neighbors give it, as SignalGetter.getSignal asks. */
   public static boolean handsPowerOn(BlockState state, SignalGetter level, BlockPos pos, Direction side) {
      return state.isRedstoneConductor(level, pos);
   }
}
