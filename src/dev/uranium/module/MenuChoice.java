package dev.uranium.module;

import dev.uranium.Uranium;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import org.jspecify.annotations.Nullable;

/**
 * Whether Uranium's menus or Minecraft's are wanted. A pack says it in uranium.properties. What the player chooses in the game is in a file of its own,
 * so that it wins over the pack and is still there when an update of the pack brings its uranium.properties again.
 */
public final class MenuChoice {
   public static final String PART = "menus.replace_vanilla_screens";
   static final String LINE = "menus.style";
   private static final String HEADER = "# What you chose in the game. It wins over uranium.properties, which can come from a modpack.\n";
   private final Path file;
   private final Choices choices;
   private @Nullable Boolean player;

   private MenuChoice(Path file, Choices choices) {
      this.file = file;
      this.choices = choices;
   }

   static MenuChoice read(Path settings, Choices choices) {
      MenuChoice result = new MenuChoice(settings.resolveSibling("uranium-player.properties"), choices);
      if (Files.exists(result.file)) {
         Properties properties = new Properties();

         try (Reader reader = Files.newBufferedReader(result.file, StandardCharsets.UTF_8)) {
            properties.load(reader);
            result.player = uranium(properties.getProperty(LINE, ""));
         } catch (IOException | IllegalArgumentException e) {
            Uranium.LOGGER.warn("Could not read {}, the menus are chosen by uranium.properties", result.file, e);
         }
      }

      return result;
   }

   /** Null for a word that is neither of the two. */
   static @Nullable Boolean uranium(String style) {
      return switch (style.trim()) {
         case "uranium" -> true;
         case "minecraft" -> false;
         default -> null;
      };
   }

   /** What is wanted: first the player, then the pack, then the old line for the whole part. Minecraft's if nobody says anything. */
   public boolean isUranium() {
      if (this.player != null) {
         return this.player;
      }

      Boolean pack = this.choices.menuStyle();
      Boolean part = this.choices.get(PART);
      return !Boolean.FALSE.equals(part) && (pack != null ? pack : Boolean.TRUE.equals(part));
   }

   boolean playerWantsUranium() {
      return Boolean.TRUE.equals(this.player);
   }

   public void choose(boolean uranium) throws IOException {
      this.player = uranium;
      Files.createDirectories(this.file.getParent());
      Path temporary = this.file.resolveSibling(this.file.getFileName() + ".tmp");
      Files.writeString(temporary, HEADER + LINE + "=" + (uranium ? "uranium" : "minecraft") + "\n", StandardCharsets.UTF_8);
      Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
   }
}
