package dev.uranium.world;

import dev.uranium.compat.Additions;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockShapeCache {
   public static final Direction[] NO_DIRECTIONS = new Direction[0];
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final int SUPPORT_TYPES = SupportType.values().length;
   private static final boolean STANDARD_SUPPORT = SUPPORT_TYPES == 3
      && SupportType.FULL.ordinal() == 0
      && SupportType.CENTER.ordinal() == 1
      && SupportType.RIGID.ordinal() == 2;
   private static final VoxelShape CENTER_SUPPORT = Block.column(2.0, 0.0, 10.0);
   private static final VoxelShape RIGID_SUPPORT = Shapes.join(Shapes.block(), Block.column(12.0, 0.0, 16.0), BooleanOp.ONLY_FIRST);
   private static final boolean[] ALL_STURDY = new boolean[DIRECTIONS.length * 3];
   private static final boolean[] NONE_STURDY = new boolean[DIRECTIONS.length * 3];
   private static final boolean BEHAVIOUR_MODIFIED = Additions.byOthers(BlockBehaviour.class);
   private static final Object STURDY_LOCK = new Object();
   private static final IdentityHashMap<VoxelShape, boolean[]> STURDY_BY_SHAPE = new IdentityHashMap<>(512);
   private static final Object OCCLUSION_LOCK = new Object();
   private static final IdentityHashMap<VoxelShape, VoxelShape[]> OCCLUSION_BY_SHAPE = new IdentityHashMap<>(512);
   private static final Map<BlockShapeCache.WallKey, Function<BlockState, VoxelShape>> WALL_SHAPES = new ConcurrentHashMap<>();
   private static final Map<BlockShapeCache.CrossKey, Function<BlockState, VoxelShape>> CROSS_SHAPES = new ConcurrentHashMap<>();
   private static final ClassValue<Boolean> CUSTOM_SUPPORT = new ClassValue<Boolean>() {
      protected Boolean computeValue(Class<?> type) {
         if (BlockShapeCache.BEHAVIOUR_MODIFIED) {
            return Boolean.TRUE;
         }

         for (Class<?> current = type; current != null && current != BlockBehaviour.class; current = current.getSuperclass()) {
            try {
               current.getDeclaredMethod("getBlockSupportShape", BlockState.class, BlockGetter.class, BlockPos.class);
               return Boolean.TRUE;
            } catch (LinkageError | RuntimeException e) {
               return Boolean.TRUE;
            } catch (NoSuchMethodException var4) {
            }
         }

         return Boolean.FALSE;
      }
   };

   private BlockShapeCache() {
   }

   public static boolean canCacheSupport() {
      return STANDARD_SUPPORT;
   }

   public static boolean isFullBlock(VoxelShape shape) {
      if (shape == Shapes.block()) {
         return true;
      } else {
         return shape == Shapes.empty() ? false : Block.isShapeFullBlock(shape);
      }
   }

   public static boolean[] faceSturdy(BlockState state, VoxelShape collisionShape) {
      VoxelShape support = CUSTOM_SUPPORT.get(state.getBlock().getClass())
         ? state.getBlockSupportShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
         : collisionShape;
      return faceSturdyForShape(support);
   }

   public static boolean[] faceSturdyForShape(VoxelShape support) {
      if (support == Shapes.block()) {
         return ALL_STURDY;
      }

      if (support == Shapes.empty()) {
         return NONE_STURDY;
      }

      synchronized (STURDY_LOCK) {
         boolean[] cached = STURDY_BY_SHAPE.get(support);
         if (cached != null) {
            return cached;
         }
      }

      boolean[] result = new boolean[DIRECTIONS.length * 3];

      for (Direction direction : DIRECTIONS) {
         int base = direction.ordinal() * 3;
         VoxelShape face = support.getFaceShape(direction);
         result[base] = Block.isFaceFull(support, direction);
         result[base + 1] = !Shapes.joinIsNotEmpty(face, CENTER_SUPPORT, BooleanOp.ONLY_SECOND);
         result[base + 2] = !Shapes.joinIsNotEmpty(face, RIGID_SUPPORT, BooleanOp.ONLY_SECOND);
      }

      synchronized (STURDY_LOCK) {
         boolean[] existing = STURDY_BY_SHAPE.putIfAbsent(support, result);
         return existing != null ? existing : result;
      }
   }

   public static VoxelShape[] faceOcclusionShapes(VoxelShape occlusion) {
      synchronized (OCCLUSION_LOCK) {
         VoxelShape[] cached = OCCLUSION_BY_SHAPE.get(occlusion);
         if (cached != null) {
            return cached;
         }
      }

      VoxelShape[] result = new VoxelShape[DIRECTIONS.length];

      for (Direction direction : DIRECTIONS) {
         VoxelShape face = occlusion.getFaceShape(direction);
         // As NeoForge's initCache does: a face that is a whole square becomes the one shared full shape, which later checks know at once.
         if (face != Shapes.empty() && face != Shapes.block() && Block.isShapeFullBlock(face)) {
            face = Shapes.block();
         }
         result[direction.ordinal()] = face;
      }

      synchronized (OCCLUSION_LOCK) {
         VoxelShape[] existing = OCCLUSION_BY_SHAPE.putIfAbsent(occlusion, result);
         return existing != null ? existing : result;
      }
   }

   public static Function<BlockState, VoxelShape> wallShapes(float postHeight, float wallTop) {
      return WALL_SHAPES.computeIfAbsent(
         new BlockShapeCache.WallKey(Float.floatToRawIntBits(postHeight), Float.floatToRawIntBits(wallTop)), key -> buildWallShapes(postHeight, wallTop)
      );
   }

   private static Function<BlockState, VoxelShape> buildWallShapes(float postHeight, float wallTop) {
      VoxelShape post = Block.column(8.0, 0.0, postHeight);
      Map<Direction, VoxelShape> low = Shapes.rotateHorizontal(Block.boxZ(6.0, 0.0, wallTop, 0.0, 11.0));
      Map<Direction, VoxelShape> tall = Shapes.rotateHorizontal(Block.boxZ(6.0, 0.0, postHeight, 0.0, 11.0));
      WallSide[] sides = WallSide.values();
      VoxelShape[] table = new VoxelShape[162];

      for (int up = 0; up < 2; up++) {
         for (WallSide north : sides) {
            for (WallSide east : sides) {
               for (WallSide south : sides) {
                  for (WallSide west : sides) {
                     VoxelShape shape = up == 1 ? post : Shapes.empty();

                     for (Entry<Direction, ?> entry : WallBlock.PROPERTY_BY_DIRECTION.entrySet()) {
                        Direction dir = entry.getKey();

                        WallSide side = switch (dir) {
                           case NORTH -> north;
                           case EAST -> east;
                           case SOUTH -> south;
                           case WEST -> west;
                           default -> WallSide.NONE;
                        };

                        shape = Shapes.or(shape, switch (side) {
                           case NONE -> Shapes.empty();
                           case LOW -> (VoxelShape)low.get(dir);
                           case TALL -> (VoxelShape)tall.get(dir);
                        });
                     }

                     table[wallIndex(up == 1, north, east, south, west)] = shape;
                  }
               }
            }
         }
      }

      return state -> table[wallIndex(
         state.getValue(WallBlock.UP),
         state.getValue(WallBlock.NORTH),
         state.getValue(WallBlock.EAST),
         state.getValue(WallBlock.SOUTH),
         state.getValue(WallBlock.WEST)
      )];
   }

   private static int wallIndex(boolean up, WallSide north, WallSide east, WallSide south, WallSide west) {
      return (up ? 81 : 0) + north.ordinal() * 27 + east.ordinal() * 9 + south.ordinal() * 3 + west.ordinal();
   }

   public static Function<BlockState, VoxelShape> crossShapes(float postWidth, float postHeight, float wallWidth, float wallBottom, float wallTop) {
      BlockShapeCache.CrossKey key = new BlockShapeCache.CrossKey(
         Float.floatToRawIntBits(postWidth),
         Float.floatToRawIntBits(postHeight),
         Float.floatToRawIntBits(wallWidth),
         Float.floatToRawIntBits(wallBottom),
         Float.floatToRawIntBits(wallTop)
      );
      return CROSS_SHAPES.computeIfAbsent(key, k -> buildCrossShapes(postWidth, postHeight, wallWidth, wallBottom, wallTop));
   }

   private static Function<BlockState, VoxelShape> buildCrossShapes(float postWidth, float postHeight, float wallWidth, float wallBottom, float wallTop) {
      VoxelShape post = Block.column(postWidth, 0.0, postHeight);
      Map<Direction, VoxelShape> arms = Shapes.rotateHorizontal(Block.boxZ(wallWidth, wallBottom, wallTop, 0.0, 8.0));
      VoxelShape[] table = new VoxelShape[16];

      for (int mask = 0; mask < 16; mask++) {
         VoxelShape shape = post;

         for (Direction dir : CrossCollisionBlock.PROPERTY_BY_DIRECTION.keySet()) {
            int bit = switch (dir) {
               case NORTH -> 1;
               case EAST -> 2;
               case SOUTH -> 4;
               case WEST -> 8;
               default -> 0;
            };
            if ((mask & bit) != 0) {
               shape = Shapes.or(shape, arms.get(dir));
            }
         }

         table[mask] = shape;
      }

      return state -> {
         int maskx = (state.getValue(CrossCollisionBlock.NORTH) ? 1 : 0)
            | (state.getValue(CrossCollisionBlock.EAST) ? 2 : 0)
            | (state.getValue(CrossCollisionBlock.SOUTH) ? 4 : 0)
            | (state.getValue(CrossCollisionBlock.WEST) ? 8 : 0);
         return table[maskx];
      };
   }

   static {
      Arrays.fill(ALL_STURDY, true);
   }

   private record CrossKey(int postWidth, int postHeight, int wallWidth, int wallBottom, int wallTop) {
   }

   private record WallKey(int postHeight, int wallTop) {
   }
}
