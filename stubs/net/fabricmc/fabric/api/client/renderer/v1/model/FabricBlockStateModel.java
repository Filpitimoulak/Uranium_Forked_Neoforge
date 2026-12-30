package net.fabricmc.fabric.api.client.renderer.v1.model;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Only for compiling, never in the jar: the part of Fabric API (Apache-2.0) that Uranium asks, with the names it has there. */
public interface FabricBlockStateModel {
   default void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest) {
      throw new UnsupportedOperationException();
   }
}
