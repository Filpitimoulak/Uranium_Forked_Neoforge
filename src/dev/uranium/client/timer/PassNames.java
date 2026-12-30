package dev.uranium.client.timer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Which pass of a frame a label of the game belongs to, and the order of the passes in the files. */
final class PassNames {
   /** More than the game can have. What comes on top is counted as the rest. */
   static final int MOST = 96;
   static final String LOOP = "Rest of the game loop";
   static final String FRAME = "Rest of the frame";
   static final String PACKETS = "Packets and tasks";
   static final String NEW_CHUNKS = PACKETS + ": new chunks";
   static final String OLD_CHUNKS = PACKETS + ": chunks left behind";
   static final String TASKS = PACKETS + ": tasks";
   static final String UPDATES = "Updates before the frame";
   static final String LIGHT_IN = UPDATES + ": light taken in";
   static final String LIGHT_WORK = UPDATES + ": light worked out";
   static final String NEXT_CHUNK = "Sections move along";
   static final String CHUNK_LOCK = "Waiting for the lock of the chunk builders";
   static final String TICK = "Game tick";
   /** What all parts of the tick begin with. The tick is their sum and the rest above. */
   static final String TICK_PART = TICK + ": ";
   static final String EXTRACTION = "Extraction";
   static final String EXTRACTION_MENUS = "Extraction: menus and HUD";
   static final String DRAWING = "Drawing: the rest";
   static final String RECORDING = "Recording: the rest";
   static final String MOBS = "Mob preparation";
   private static final String TICKING = TICK_PART + "mobs";
   /** Takes the mobs' tick apart. The clock is then read many times for every mob, which itself takes time, so only on demand and only to compare the parts. */
   private static final boolean TICKING_SPLIT = Boolean.getBoolean("uranium.timers.mobs");
   static final String MOB_UPLOADS = "Mob uploads";
   static final String CHUNK_UPLOADS = "Chunk uploads";
   static final String HAND = "Hand";
   static final String MENUS = "Menus and HUD";
   static final String FAR_LAND = "Far land";
   static final String TERRAIN_SEARCH = "Terrain: search on the card";
   static final String COMPILING = "Compiling pipelines";
   static final String WAITING = "Waiting for the card";
   static final String WAITING_WINDOW = "Waiting for the window";
   static final String LAST_COPY = "Last copy to the window";
   static final String MAIN = "Main pass: clear and rest";
   static final String BLENDING = "Improved transparency: the rest";
   static final String CLEARS = "Clears";
   /** The label under which a render pass stops for work of a compute shader. */
   static final String COMPUTE = "(compute)";
   /** In the order of a frame. */
   static final List<String> PROCESSOR = List.of(
      LOOP, PACKETS, NEW_CHUNKS, OLD_CHUNKS, TASKS, TICK, TICK_PART + "moving textures", TICK_PART + "menus and keys", TICK_PART + "camera and light",
      TICKING, TICKING + ": base tick", TICKING + ": ai", TICKING + ": jumping", TICKING + ": travel", TICKING + ": pushing", TICKING + ": turning",
      TICK_PART + "block entities", TICK_PART + "player and sounds", TICK_PART + "world", TICK_PART + "places for particles",
      TICK_PART + "particles", FRAME, "Acquire", UPDATES, LIGHT_IN, LIGHT_WORK, EXTRACTION, NEXT_CHUNK, "Section search", "Section updates",
      "Extraction: mobs", "Extraction: block entities", "Extraction: particles", EXTRACTION_MENUS, "Tasks for the card", DRAWING, MOBS, MOB_UPLOADS,
      "Draw list building", RECORDING, "Recording: terrain", "Recording: mobs", TERRAIN_SEARCH, FAR_LAND, "Handing out sections", CHUNK_LOCK, CHUNK_UPLOADS,
      HAND, MENUS, COMPILING, LAST_COPY, "Submit", WAITING, "Present", WAITING_WINDOW, "Frame limiter"
   );
   static final List<String> CARD = List.of(
      "Texture animation", "Light map", "Other uploads", CLEARS, "Other copies", "Other computing", MOB_UPLOADS,
      "Terrain: search", "Far land: uploads", "Far land: ground", "Far land: search", "Water mask", MAIN, "Sky", "Solid", "Cutout", "Terrain: hiding",
      FAR_LAND, "Far land: hiding", "Mobs and block entities", "Items",
      BLENDING, "Names and texts", "Block outline", "Translucent", "Particles", "Clouds", "Weather", "World border",
      "Debug shapes", "Glowing outlines", "Names through walls", "Shown through everything",
      CHUNK_UPLOADS, "Effects",
      HAND, MENUS, WAITING_WINDOW, LAST_COPY
   );
   private final List<String> names;
   private final Map<String, Integer> numbers = new HashMap<>();

   PassNames(List<String> known) {
      this.names = new ArrayList<>(known);
      known.forEach(name -> this.numbers.put(name, this.numbers.size()));
   }

   /** New passes, for example of other mods, come behind the known ones. */
   int number(String name) {
      Integer number = this.numbers.get(name);
      if (number == null) {
         if (this.names.size() == MOST - 1) {
            name = "Everything else";
         } else if (this.names.size() == MOST) {
            return MOST - 1;
         }

         number = this.names.size();
         this.names.add(name);
         this.numbers.put(name, number);
      }

      return number;
   }

   String name(int number) {
      return this.names.get(number);
   }

   int count() {
      return this.names.size();
   }

   List<String> all() {
      return List.copyOf(this.names);
   }

   /** For a section of the game's profiler inside the pass above. Null: it belongs to the pass above. */
   static @Nullable String processor(String above, String label) {
      return switch (above) {
         case LOOP -> switch (label) {
            case "scheduledPacketProcessing" -> PACKETS;
            case "scheduledExecutables" -> TASKS;
            case "tick" -> TICK;
            case "frame" -> FRAME;
            default -> null;
         };
         case TICK -> switch (label) {
            case "textures" -> TICK_PART + "moving textures";
            case "gui", "Keybindings" -> TICK_PART + "menus and keys";
            case "gameRenderer" -> TICK_PART + "camera and light";
            case "entities" -> TICKING;
            case "blockEntities" -> TICK_PART + "block entities";
            // The game has no section of its own for the sounds. They come behind the player.
            case "playerSync" -> TICK_PART + "player and sounds";
            case "level" -> TICK_PART + "world";
            case "animateTick" -> TICK_PART + "places for particles";
            case "particles" -> TICK_PART + "particles";
            default -> null;
         };
         // The section around each mob has the name of its kind and stays with the rest.
         case TICKING -> switch (label) {
            case "entityBaseTick", "livingEntityBaseTick", "mobBaseTick" -> TICKING + ": base tick";
            case "ai" -> TICKING + ": ai";
            case "jump" -> TICKING + ": jumping";
            case "travel" -> TICKING + ": travel";
            case "push" -> TICKING + ": pushing";
            case "headTurn", "rangeChecks" -> TICKING + ": turning";
            default -> null;
         };
         case FRAME -> switch (label) {
            case "update window" -> "Acquire";
            case "update" -> UPDATES;
            case "extract" -> EXTRACTION;
            case "gpuAsync" -> "Tasks for the card";
            case "render" -> DRAWING;
            case "swapchainBlit" -> LAST_COPY;
            case "submit" -> "Submit";
            case "present" -> "Present";
            case "frameLimiter" -> "Frame limiter";
            default -> null;
         };
         case UPDATES -> switch (label) {
            case "populateLightUpdates" -> LIGHT_IN;
            case "runLightUpdates" -> LIGHT_WORK;
            default -> null;
         };
         case EXTRACTION -> switch (label) {
            case "applyFrustum" -> "Section search";
            case "sectionUpdates" -> "Section updates";
            case "entities" -> "Extraction: mobs";
            case "blockEntities" -> "Extraction: block entities";
            case "particles" -> "Extraction: particles";
            case "gui" -> EXTRACTION_MENUS;
            default -> null;
         };
         case DRAWING -> switch (label) {
            case "repositionCamera" -> NEXT_CHUNK;
            case "submitFeatures", "prepareFeatures" -> MOBS;
            case "setupFrameGraph" -> "Draw list building";
            case "executeFrameGraph" -> RECORDING;
            case "compileSections" -> "Handing out sections";
            case "uploadTerrainBuffers" -> CHUNK_UPLOADS;
            case "updateSectionOcclusion" -> "Section search";
            case "hand", "screenEffects" -> HAND;
            case "gui" -> MENUS;
            default -> null;
         };
         case MOBS -> label.equals("uploadSharedVertexBuffer") ? MOB_UPLOADS : null;
         case RECORDING -> switch (label) {
            case "solidTerrain", "translucentTerrain" -> "Recording: terrain";
            case "renderSolidFeatures", "renderTranslucentFeatures" -> "Recording: mobs";
            default -> null;
         };
         default -> null;
      };
   }

   /** Nothing inside these is told apart. They have many small sections, and looking each of them up would cost time. */
   static boolean isOnePiece(String processorPass) {
      if (TICKING_SPLIT && processorPass.equals(TICKING)) {
         return false;
      }

      return processorPass.startsWith(TICK_PART) || processorPass.equals(EXTRACTION_MENUS) || processorPass.equals(MENUS) || processorPass.equals(HAND);
   }

   /** For a render pass that begins while the processor is in the given pass. */
   static String renderPass(String processor, String label) {
      if (processor.equals(MENUS) || processor.equals(HAND)) {
         return processor;
      }

      if (label.contains("entity_outline")) {
         return "Glowing outlines";
      }

      if (label.startsWith("Animate ")) {
         return "Texture animation";
      }

      if (label.startsWith("Post pass ")) {
         return "Effects";
      }

      return switch (label) {
         case "Update light" -> "Light map";
         case "Main", "Solid", "Translucent" -> MAIN;
         case "OIT" -> BLENDING;
         case "Sky", "Clouds", "Water mask" -> label;
         case "Outline", "Blit render target" -> "Glowing outlines";
         case "See through features" -> "Names through walls";
         case "Always on top features", "Integrate always on top depth" -> "Shown through everything";
         case "Ground of distant land" -> "Far land: ground";
         default -> "Other: " + label;
      };
   }

   /** For a group of draws inside a render pass. Null: it belongs to what is around it. */
   static @Nullable String group(String above, String label) {
      if (label.equals(COMPUTE)) {
         return above.equals(FAR_LAND) ? "Far land: hiding" : "Terrain: hiding";
      }

      // Only the two passes that hold many things are taken apart.
      if (!above.equals(MAIN) && !above.equals(BLENDING)) {
         return null;
      }

      if (label.startsWith("Terrain layer: ")) {
         String layer = label.substring(15);
         return layer.isEmpty() ? null : Character.toUpperCase(layer.charAt(0)) + layer.substring(1);
      }

      if (label.startsWith("Particle")) {
         return "Particles";
      }

      return switch (label) {
         case "Sky", "Blit sky" -> "Sky";
         case "Clouds", "Blit clouds" -> "Clouds";
         case "Weather" -> "Weather";
         case "World Border" -> "World border";
         case "Distant land" -> FAR_LAND;
         case "Item" -> "Items";
         case "Text" -> "Names and texts";
         case "Shape Outline" -> "Block outline";
         case "Gizmo" -> "Debug shapes";
         case "Entity Model", "Shadow", "Flame", "Leash", "Custom", "Block Model", "Moving Block" -> "Mobs and block entities";
         default -> null;
      };
   }

   /** Writing to buffers and textures, outside of render passes. */
   static String upload(String processor) {
      return switch (processor) {
         case CHUNK_UPLOADS, MENUS, HAND -> processor;
         case MOBS, MOB_UPLOADS -> MOB_UPLOADS;
         case FAR_LAND -> "Far land: uploads";
         default -> "Other uploads";
      };
   }

   /** From one texture to another or back to the processor. */
   static String copy(String processor) {
      return switch (processor) {
         case MENUS, HAND -> processor;
         case FAR_LAND -> "Far land: ground";
         default -> "Other copies";
      };
   }

   static String compute(String processor) {
      return switch (processor) {
         case FAR_LAND -> "Far land: search";
         case TERRAIN_SEARCH -> "Terrain: search";
         default -> "Other computing";
      };
   }
}
