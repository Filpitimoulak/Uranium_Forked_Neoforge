package dev.uranium.client.distant;

import dev.uranium.Uranium;
import dev.uranium.client.mesh.FabricBlocks;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.FabricTextureAtlas;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * Models that another mod has put in, such as connected textures. What they look like is only known when Fabric API's renderer asks them with a place in the
 * world, so far land asks the same way: once for each block, on the game thread, not for every column.
 */
final class ChangedModels {
   private static final boolean FABRIC = FabricLoader.getInstance().isModLoaded("fabric-renderer-api-v1");
   /** At the height of the sea, because some packs have other pictures further up or down. */
   private static final BlockPos PLACE = new BlockPos(0, 64, 0);
   private static boolean failed;

   private ChangedModels() {
   }

   /** The faces that a chunk would get on this side, or null if the model is one of the game's own or can't say. */
   static @Nullable Faces ask(BlockStateModel model, BlockState state, Direction side) {
      if (!FABRIC || FabricBlocks.isOrdinary(model)) {
         return null;
      }

      try {
         Faces faces = Asked.faces(model, state, side);
         return faces.quads.isEmpty() ? null : faces;
      } catch (RuntimeException | LinkageError | StackOverflowError e) {
         if (!failed) {
            failed = true;
            Uranium.LOGGER.warn("The model of {} did not answer as it does in a chunk. Distant land takes the plain one, for others like it, too", state, e);
         }

         return null;
      }
   }

   /** Colors: of the faces that have one of their own, all others are white. */
   record Faces(List<BakedQuad> quads, Map<BakedQuad, Integer> colors) {
   }

   /** In a class of its own, because Fabric API may be missing. */
   private static final class Asked {
      static Faces faces(BlockStateModel model, BlockState state, Direction side) {
         SpriteFinder sprites = ((FabricTextureAtlas)Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS)).spriteFinder();
         Faces faces = new Faces(new ArrayList<>(), new IdentityHashMap<>());
         QuadEmitter emitter = Renderer.get().quadEmitter(quad -> {
            if (quad.cullFace() == side || quad.cullFace() == null && quad.lightFace() == side) {
               BakedQuad baked = quad.toBakedQuad(sprites.find(quad));
               faces.quads.add(baked);
               int color = ARGB.average(ARGB.average(quad.color(0), quad.color(1)), ARGB.average(quad.color(2), quad.color(3))) & 0xFFFFFF;
               if (color != 0xFFFFFF) {
                  faces.colors.put(baked, color);
               }
            }
         });
         ((FabricBlockStateModel)model).emitQuads(emitter, new Plane(state, side), PLACE, state, RandomSource.create(42L), face -> face != null && face != side);
         return faces;
      }
   }

   /** Half a world full of this block and nothing on the side that is asked for: flat ground, or a wall. Most of far land lies among its like. */
   private record Plane(BlockState state, Direction side) implements BlockAndTintGetter {
      @Override
      public BlockState getBlockState(BlockPos pos) {
         int out = (pos.getX() - PLACE.getX()) * this.side.getStepX() + (pos.getY() - PLACE.getY()) * this.side.getStepY() + (pos.getZ() - PLACE.getZ()) * this.side.getStepZ();
         return out > 0 ? Blocks.AIR.defaultBlockState() : this.state;
      }

      @Override
      public FluidState getFluidState(BlockPos pos) {
         return this.getBlockState(pos).getFluidState();
      }

      @Override
      public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
         return null;
      }

      @Override
      public int getBlockTint(BlockPos pos, ColorResolver color) {
         return -1;
      }

      @Override
      public CardinalLighting cardinalLighting() {
         return CardinalLighting.DEFAULT;
      }

      @Override
      public LevelLightEngine getLightEngine() {
         return LevelLightEngine.EMPTY;
      }

      @Override
      public int getHeight() {
         return 384;
      }

      @Override
      public int getMinY() {
         return -64;
      }
   }
}
