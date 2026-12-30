package dev.uranium.client.menu.preview;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The list of the preview pictures, assets/uranium/previews/previews.txt. One line for each picture, in the order of the steps.
 * The game reads it to know which settings have pictures.
 */
public record PreviewList(List<PreviewList.Line> lines) {
   public static final String FOLDER = "assets/uranium/previews/";
   /** The pictures' shape, 16:9. All of them have one size: this, or SHARP_WIDTH wide. */
   public static final int WIDTH = 320;
   public static final int HEIGHT = 180;
   public static final int SHARP_WIDTH = 640;

   /** One of the two sizes. */
   public static boolean isSize(int width, int height) {
      return (width == WIDTH || width == SHARP_WIDTH) && height * WIDTH == width * HEIGHT;
   }
   /** All pictures together. */
   public static final int ALL_AT_MOST = 1536 * 1024;

   public record Line(String setting, String step) {
      public String file() {
         return this.setting + "-" + this.step + ".jpg";
      }
   }

   public static PreviewList parse(List<String> text) {
      List<Line> lines = new ArrayList<>();
      for (String raw : text) {
         String line = raw.replaceFirst("#.*", "").trim();
         if (line.isEmpty()) continue;
         String[] w = line.split("\\s+");
         if (w.length != 2) throw new IllegalArgumentException("a line of previews.txt is a setting and a step: " + raw);
         lines.add(new Line(w[0], w[1]));
      }
      return new PreviewList(List.copyOf(lines));
   }

   /** From the class path, as the game sees it. */
   public static PreviewList read() {
      try (InputStream in = PreviewList.class.getClassLoader().getResourceAsStream(FOLDER + "previews.txt")) {
         if (in == null) throw new IOException(FOLDER + "previews.txt is not on the class path");
         return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }
   }

   /** The steps of one setting in their order, empty if it has no pictures. */
   public List<Line> steps(String setting) {
      return this.lines.stream().filter(line -> line.setting().equals(setting)).toList();
   }
}
