package dev.uranium.client.mesh;

import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel.Selector;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.BakedQuad.MaterialInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class FabricBlocks {
   private static final Direction[] SIDES = Direction.values();
   private static final boolean KNOWN_RENDERER = isKnownRenderer();
   private static final byte FOREIGN = 1;
   private static final byte ORDINARY = 2;
   private static final byte ORDINARY_TINTED = 3;
   private static final int LAST_TINT = 15;
   private final MeshSnapshot around;
   private final RandomSource random = RandomSource.createThreadLocalInstance(0L);
   private final List<BlockStateModelPart> parts = new ObjectArrayList();
   private final Reference2ByteOpenHashMap<BlockStateModel> kinds = new Reference2ByteOpenHashMap();
   private final FabricLight light = new FabricLight();
   private final MutableBlockPos lightPos = new MutableBlockPos();
   private boolean smoothLighting;
   private BlockColors colors;
   private @Nullable Function<ChunkSectionLayer, SectionBufferBuilder> layers;
   private List<BlockTintSource> tints = List.of();
   private int lastTint;
   private int lastColor;

   FabricBlocks(MeshSnapshot around) {
      this.around = around;
   }

   private static boolean isKnownRenderer() {
      String version = FabricLoader.getInstance()
         .getModContainer("fabric-renderer-indigo")
         .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
         .orElse("");

      try {
         Class<?> settings = Class.forName("net.fabricmc.fabric.impl.client.indigo.Indigo");
         String mode = String.valueOf(settings.getField("AMBIENT_OCCLUSION_MODE").get(null));
         return version.startsWith("10.")
            && (mode.equals("HYBRID") || mode.equals("EMULATE"))
            && settings.getField("FIX_SMOOTH_LIGHTING_OFFSET").getBoolean(null)
            && settings.getField("FIX_MEAN_LIGHT_CALCULATION").getBoolean(null)
            && settings.getField("FIX_EXTERIOR_VERTEX_LIGHTING").getBoolean(null);
      } catch (ReflectiveOperationException | LinkageError e) {
         return false;
      }
   }

   public void begin(boolean smoothLighting, BlockColors colors, Function<ChunkSectionLayer, SectionBufferBuilder> layers) {
      this.smoothLighting = smoothLighting;
      this.colors = colors;
      this.layers = layers;
      this.kinds.clear();
   }

   public boolean add(float x, float y, float z, BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed) {
      int cell = this.around.cellInSection(pos);
      if (KNOWN_RENDERER && this.layers != null && cell >= 0) {
         byte kind = this.kindOf(model);
         if (kind == 1) {
            return false;
         }

         this.tints = kind == 3 ? this.colors.getTintSources(state) : List.of();
         if (kind == 3 && this.tints.isEmpty()) {
            return false;
         }

         this.lastTint = -1;
         this.random.setSeed(seed);
         model.collectParts(this.random, this.parts);

         try {
            Vec3 offset = state.getOffset(pos);
            this.addParts((float)(x + offset.x), (float)(y + offset.y), (float)(z + offset.z), level, pos, state, cell);
         } finally {
            this.parts.clear();
         }

         return true;
      } else {
         return false;
      }
   }

   private void addParts(float x, float y, float z, BlockAndTintGetter level, BlockPos pos, BlockState state, int cell) {
      boolean smooth = this.smoothLighting && state.getLightEmission() == 0;
      boolean solidLeaves = state.getBlock() instanceof LeavesBlock
         && ModelBlockRenderer.forceOpaque(Minecraft.getInstance().options.cutoutLeaves().get(), state);
      int asked = 0;
      int hidden = 0;

      for (int i = 0; i < this.parts.size(); i++) {
         BlockStateModelPart part = this.parts.get(i);
         boolean partSmooth = smooth && part.useAmbientOcclusion();

         for (int side = 0; side <= SIDES.length; side++) {
            Direction direction = side < SIDES.length ? SIDES[side] : null;
            List<BakedQuad> quads = part.getQuads(direction);
            if (!quads.isEmpty()) {
               if (direction != null) {
                  int bit = 1 << side;
                  if ((asked & bit) == 0) {
                     asked |= bit;
                     if (!Block.shouldRenderFace(state, this.around.stateAt(cell + MeshSnapshot.step(direction)), direction)) {
                        hidden |= bit;
                     }
                  }

                  if ((hidden & bit) != 0) {
                     continue;
                  }
               }

               for (int j = 0; j < quads.size(); j++) {
                  this.addFace(x, y, z, level, pos, state, cell, quads.get(j), direction, partSmooth, solidLeaves);
               }
            }
         }
      }
   }

   private void addFace(
      float x,
      float y,
      float z,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      int cell,
      BakedQuad quad,
      @Nullable Direction hiddenBy,
      boolean smooth,
      boolean solidLeaves
   ) {
      MaterialInfo material = quad.materialInfo();
      FabricShape shape = FabricShape.of(quad);
      Direction shadedLike = material.shadeDirectionOverride();
      float shadeOfSide = level.cardinalLighting().byFace(shadedLike != null ? shadedLike : shape.side);
      int emission = material.lightEmission();
      FabricLight light = this.light;
      if (smooth) {
         light.smooth(this.around, cell, shape, shape.outside(state, level, pos), shadeOfSide, emission);
      } else {
         light.flat(emission == 15 ? 0 : this.lightAt(level, pos, state, shape, hiddenBy), shadeOfSide, emission);
      }

      int tint = material.tintIndex();
      ChunkSectionLayer layer = solidLeaves ? ChunkSectionLayer.SOLID : material.layer();
      this.layers.apply(layer).addQuad(quad, x, y, z, tint == -1 ? -1 : this.color(level, pos, state, tint), light.brightness, light.coords);
   }

   private int lightAt(BlockAndTintGetter level, BlockPos pos, BlockState state, FabricShape shape, @Nullable Direction hiddenBy) {
      this.lightPos.set(pos);
      if (hiddenBy != null) {
         this.lightPos.move(hiddenBy);
      } else if (shape.outside(state, level, pos)) {
         this.lightPos.move(shape.side);
      }

      return LightCoordsUtil.getLightCoords(this.around, level, state, this.lightPos);
   }

   private int color(BlockAndTintGetter level, BlockPos pos, BlockState state, int tint) {
      if (tint != this.lastTint) {
         this.lastColor = tint < this.tints.size() ? this.tints.get(tint).colorInWorld(state, level, pos) : -1;
         this.lastTint = tint;
      }

      return this.lastColor;
   }

   private byte kindOf(BlockStateModel model) {
      byte kind = this.kinds.getByte(model);
      if (kind == 0) {
         kind = findKind(model);
         this.kinds.put(model, kind);
      }

      return kind;
   }

   /** Whether it is one of the game's own, all the way in, so that its parts say everything about it. */
   public static boolean isOrdinary(BlockStateModel model) {
      return findKind(model) != FOREIGN;
   }

   private static byte findKind(BlockStateModel model) {
      if (model.getClass() == SingleVariant.class) {
         return ((SingleVariant)model).model instanceof SimpleModelWrapper part && part.quads().getClass() == QuadCollection.class ? kindOf(part.quads()) : 1;
      }

      byte kind = 2;
      if (model.getClass() == WeightedVariants.class) {
         for (Weighted<BlockStateModel> variant : ((WeightedVariants)model).list.unwrap()) {
            kind = both(kind, findKind(variant.value()));
         }

         return kind;
      } else {
         if (model.getClass() != MultiPartModel.class) {
            return 1;
         }

         for (Selector<BlockStateModel> selector : ((MultiPartModel)model).shared.selectors) {
            kind = both(kind, findKind(selector.model()));
         }

         return kind;
      }
   }

   private static byte both(byte a, byte b) {
      return a != 1 && b != 1 ? (a > b ? a : b) : 1;
   }

   private static byte kindOf(QuadCollection quads) {
      byte kind = 2;

      for (BakedQuad quad : quads.getAll()) {
         int tint = quad.materialInfo().tintIndex();
         if (tint < -1 || tint > 15) {
            return 1;
         }

         if (tint != -1) {
            kind = 3;
         }
      }

      return kind;
   }
}
