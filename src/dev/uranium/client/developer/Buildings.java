package dev.uranium.client.developer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

enum Buildings {
   HALL("lights-1", new BlockPos(-2, 230, -2)) {
      @Override
      List<String> commands() {
         List<String> commands = new ArrayList<>();

         for (int room = 0; room < 4; room++) {
            int y = 230 + room * 9;
            commands.add("fill -2 %d -2 26 %d 15 minecraft:stone_bricks".formatted(y - 1, y + 6));
            commands.add("fill -1 %d -1 25 %d 14 minecraft:air".formatted(y, y + 5));
            commands.add("fill -1 %d -1 25 %d 14 minecraft:oak_planks".formatted(y - 1, y - 1));

            for (int cell = 0; cell < 6; cell++) {
               int x = cell * 4 + 2;
               if (cell > 0) {
                  commands.add("fill %d %d -1 %d %d 0 minecraft:stone_bricks".formatted(x - 2, y, x - 2, y + 5));
               }

               String light = Buildings.LIGHTS[room * 6 + cell];
               if (light.equals("lava")) {
                  commands.add("setblock %d %d 1 minecraft:lava".formatted(x, y - 1));
               } else if (!light.equals("lantern") && !light.equals("soul_lantern")) {
                  boolean stands = light.contains("torch")
                     || light.contains("candle")
                     || light.contains("rod")
                     || light.contains("cluster")
                     || light.contains("campfire");
                  commands.add("setblock %d %d 1 minecraft:%s".formatted(x, y + (stands ? 0 : 1), light));
               } else {
                  commands.add("setblock %d %d 1 minecraft:%s[hanging=true]".formatted(x, y + 3, light));
                  commands.add("setblock %d %d 1 minecraft:iron_chain".formatted(x, y + 4));
                  commands.add("setblock %d %d 1 minecraft:iron_chain".formatted(x, y + 5));
               }
            }
         }

         return commands;
      }
   },
   LAWN("lights-night", new BlockPos(0, 0, -42)) {
      @Override
      List<String> commands() {
         int ground = Buildings.ground();
         List<String> commands = new ArrayList<>();
         commands.add("fill -8 %d -52 32 %d -28 minecraft:grass_block".formatted(ground - 1, ground - 1));
         commands.add("fill -8 %d -52 32 %d -28 minecraft:air".formatted(ground, ground + 12));
         int[] chosen = new int[]{0, 1, 2, 8, 6, 14, 12, 3, 7, 13, 11, 10};

         for (int i = 0; i < chosen.length; i++) {
            commands.add("setblock %d %d %d minecraft:%s".formatted(i % 6 * 5, ground, i < 6 ? -42 : -47, Buildings.LIGHTS[chosen[i]]));
         }

         return commands;
      }

      @Override
      BlockPos proof() {
         return super.proof().atY(Buildings.ground());
      }
   },
   CHART("chart-sun", new BlockPos(80, 229, -16)) {
      @Override
      List<String> commands() {
         List<String> commands = new ArrayList<>(List.of("fill 80 %d -16 124 %d 24 minecraft:grass_block".formatted(229, 229)));

         for (int i = 0; i < Buildings.COLORS.length; i++) {
            int y = 236 - i / 8 * 2;
            int west = i % 8 * 2 - 8;
            int east = 6 - i % 8 * 2;
            commands.add("fill 100 %d %d 100 %d %d minecraft:%s".formatted(y, west, y + 1, west + 1, Buildings.COLORS[i]));
            commands.add("fill 101 %d %d 101 %d %d minecraft:%s".formatted(y, east, y + 1, east + 1, Buildings.COLORS[i]));
            commands.add(
               "fill %d %d %d %d %d %d minecraft:%s".formatted(110 + i / 8 * 2, 229, i % 8 * 2 - 8, 111 + i / 8 * 2, 229, i % 8 * 2 - 7, Buildings.COLORS[i])
            );
         }

         return commands;
      }
   },
   FLOOR("", new BlockPos(20, 190, 44)) {
      @Override
      List<String> commands() {
         return List.of("fill 20 190 44 60 190 84 minecraft:stone");
      }
   };

   private static final int HIGH = 230;
   private static final String[] LIGHTS = new String[]{
      "shroomlight",
      "glowstone",
      "sea_lantern",
      "ochre_froglight",
      "pearlescent_froglight",
      "verdant_froglight",
      "lantern",
      "soul_lantern",
      "torch",
      "soul_torch",
      "end_rod",
      "candle[candles=4,lit=true]",
      "redstone_lamp[lit=true]",
      "jack_o_lantern[facing=south]",
      "campfire",
      "soul_campfire",
      "copper_bulb[lit=true]",
      "beacon",
      "magma_block",
      "lava",
      "crying_obsidian",
      "respawn_anchor[charges=4]",
      "amethyst_cluster",
      "redstone_torch"
   };
   private static final String[] COLORS = new String[]{
      "white_concrete",
      "light_gray_concrete",
      "gray_concrete",
      "black_concrete",
      "brown_concrete",
      "red_concrete",
      "orange_concrete",
      "yellow_concrete",
      "lime_concrete",
      "green_concrete",
      "cyan_concrete",
      "light_blue_concrete",
      "blue_concrete",
      "purple_concrete",
      "magenta_concrete",
      "pink_concrete",
      "snow_block",
      "sand",
      "red_sand",
      "dirt",
      "stone",
      "deepslate",
      "oak_planks",
      "spruce_planks",
      "birch_planks",
      "bricks",
      "netherrack",
      "moss_block",
      "terracotta",
      "gold_block",
      "iron_block",
      "copper_block"
   };
   private final String scene;
   private final BlockPos proof;

   Buildings(String scene, BlockPos proof) {
      this.scene = scene;
      this.proof = proof;
   }

   abstract List<String> commands();

   BlockPos proof() {
      return this.proof;
   }

   private static int ground() {
      return (int)Math.floor(TestScene.named("lights-night").y() - 3.0);
   }

   static Buildings of(TestScene scene) {
      return switch (scene.group()) {
         case "chart" -> CHART;
         case "lights" -> !scene.name().equals("lights-night") && !scene.name().equals("lights-day") ? HALL : LAWN;
         default -> null;
      };
   }
}
