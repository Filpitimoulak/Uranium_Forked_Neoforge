package dev.uranium.client.menu.preview;

import dev.uranium.Uranium;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * One preview, two painters. This is the one preview: which setting is shown, reading its pictures and giving them back, how
 * much of it shows, and the line between the steps with its times. UraniumLook paints it on Uranium's pages, MinecraftLook on the pages in Minecraft's
 * look; only the drawing differs. A setting with more than two steps shows two of them at a time, one on each side of the line: when the line has reached
 * an edge, only one step is in sight, and the next one takes the place of the other behind it.
 * <p>
 * Its part is view.preview. The pictures are read when a setting that has them is chosen and its painter found room for it, never
 * while nothing is chosen. They are given back when another setting is chosen and when the page goes.
 */
public final class Preview {
   static final double APPEAR = 0.18;
   static final double LEAVE = 0.14;
   /** Pixels that stay free between the two names. */
   static final int BETWEEN_NAMES = 6;
   static final double TRAVEL = 1.6;
   static final double HOLD = 1.0;
   private static @Nullable PreviewList gameList;
   private static Pictures gamePictures = GamePictures.INSTANCE;
   private static @Nullable Preview shown;
   /** After an error the settings keep their text alone until the game is started again. */
   private static boolean broken;

   private final Object page;
   private final boolean fades;
   private final PreviewList list;
   private final Pictures pictures;
   private String setting = "";
   private List<PreviewList.Line> steps = List.of();
   /** 0 gone, 1 there; how much of it shows. Without fading it is 0 or 1. */
   private double level;
   private boolean wanted;
   private Pictures.@Nullable Read read;
   private boolean failed;
   /** 0 at the left edge of the picture, 1 at the right; the first step stands left of it. */
   private double line = 0.5;
   private double from = 0.5;
   private double to;
   private double moving = -HOLD * 0.6; // below 0: still holding
   private boolean held;
   /** The steps that stand left and right of the line. */
   private int first;
   private int last = 1;

   /** page: what the preview belongs to, Uranium's Menu or Minecraft's Screen. fades: comes and goes softly (Uranium's look) or at once (Minecraft's). */
   public Preview(Object page, boolean fades, PreviewList list, Pictures pictures) {
      this.page = page;
      this.fades = fades;
      this.list = list;
      this.pictures = pictures;
   }

   public static boolean isOn() {
      return !broken && UraniumMixinPlugin.states().isOn("view.preview");
   }

   static void stop(Throwable e) {
      broken = true;
      Uranium.LOGGER.error("The pictures of the settings are off until the game is started again", e);
   }

   /** The preview of this page in the game; the one of another page goes first, with its pictures. */
   public static Preview of(Object page, boolean fades) {
      if (shown != null && shown.page != page) away(shown.page);
      if (shown == null) {
         if (gameList == null) gameList = PreviewList.read();
         shown = new Preview(page, fades, gameList, gamePictures);
      }
      return shown;
   }

   /** For tests without the game: pictures that are counted instead of read. */
   public static void usePictures(Pictures pictures) {
      if (shown != null) away(shown.page);
      gamePictures = pictures;
   }

   /** For tests without the game: other settings with pictures than those of previews.txt; null: those again. */
   public static void useList(@Nullable PreviewList list) {
      if (shown != null) away(shown.page);
      gameList = list;
   }

   /** The preview of this page if it has one. */
   public static @Nullable Preview on(Object page) {
      return shown != null && shown.page == page ? shown : null;
   }

   /** The page is gone: the pictures go with it. */
   static void away(Object page) {
      if (shown != null && shown.page == page) {
         shown.giveBack();
         shown = null;
      }
   }

   /** The steps of a setting that has pictures, else none. Only Uranium's own settings are in the list. */
   public List<PreviewList.Line> stepsOf(String setting) {
      List<PreviewList.Line> steps = this.list.steps(setting);
      return this.failed || steps.size() < 2 ? List.of() : steps;
   }

   /**
    * Each frame. chosen: the setting under the mouse or the keyboard's focus, else null. placed: its painter found room for it. The same for both looks,
    * with the mouse, the keyboard or a controller.
    */
   public void advance(double seconds, @Nullable String chosen, boolean placed) {
      boolean wanted = chosen != null && placed && !this.stepsOf(chosen).isEmpty();
      if (wanted && !chosen.equals(this.setting)) {
         if (this.fades && this.level > 0) {
            wanted = false; // another setting with pictures: this one leaves first, then the other comes
         } else {
            this.giveBack();
            this.setting = chosen;
            this.steps = this.stepsOf(chosen);
            this.restartLine();
         }
      }
      if (wanted && this.read == null) {
         this.read = this.pictures.read(this.setting, this.steps.stream().map(PreviewList.Line::file).toList());
      }
      if (this.read != null && this.read.failed()) {
         Uranium.LOGGER.warn("The pictures of {} can't be read, the settings keep their text alone", this.setting);
         this.failed = true;
         this.giveBack();
         wanted = false;
      }
      this.wanted = wanted;
      this.level = this.fades ? Math.clamp(this.level + (wanted ? seconds / APPEAR : -seconds / LEAVE), 0.0, 1.0) : wanted ? 1.0 : 0.0;
   }

   /** Whether the chosen setting is the one shown now, not one that is still leaving. */
   public boolean isWanted() {
      return this.wanted;
   }

   public double level() {
      return this.level;
   }

   public String setting() {
      return this.setting;
   }

   /** The pictures of all steps in their order, null while they are read. */
   public @Nullable List<Identifier> textures() {
      return this.read == null ? null : this.read.textures();
   }

   /** Whether pictures are being read or held now. */
   public boolean holdsPictures() {
      return this.read != null;
   }

   public double line() {
      return this.line;
   }

   /** The names of the steps left and right of the line, the same in both looks. */
   public String firstName() {
      return stepName(this.steps.get(this.first).step());
   }

   public String lastName() {
      return stepName(this.steps.get(this.last).step());
   }

   /**
    * Both names as they stand under a picture so wide, never one over the other: if they don't fit beside each other, the longer one is cut, or both to one half.
    * widthOf: how wide a text is in the letters it is painted with.
    */
   public List<String> names(int room, ToIntFunction<String> widthOf) {
      String first = this.firstName();
      String last = this.lastName();
      int all = room - BETWEEN_NAMES;
      int half = all / 2;
      int one = widthOf.applyAsInt(first);
      int other = widthOf.applyAsInt(last);
      if (one + other <= all) return List.of(first, last);
      return List.of(cut(first, Math.max(half, all - other), widthOf), cut(last, Math.max(half, all - one), widthOf));
   }

   private static String cut(String name, int room, ToIntFunction<String> widthOf) {
      if (widthOf.applyAsInt(name) <= room) return name;
      int end = name.length();
      while (end > 1 && widthOf.applyAsInt(name.substring(0, end).stripTrailing() + "...") > room) end--;
      return name.substring(0, end).stripTrailing() + "...";
   }

   /**
    * While the pictures show. heldAt: where the mouse holds the line (0 to 1), else NaN; no easing while held. motion: false with less motion, then the
    * line stays where it is, between the first step and the last.
    */
   public void moveLine(double seconds, double heldAt, boolean motion) {
      if (!Double.isNaN(heldAt)) {
         this.line = Math.clamp(heldAt, 0.0, 1.0);
         this.held = true;
         return;
      }
      if (this.held) {
         // let go: rest a moment where it was left, then on to the side farther away
         this.held = false;
         this.from = this.line;
         this.to = this.line < 0.5 ? 1.0 : 0.0;
         this.moving = -HOLD;
      }
      if (!motion) {
         this.first = 0;
         this.last = this.steps.size() - 1;
         return;
      }
      this.last = this.first + 1;
      this.moving += seconds;
      if (this.moving < 0) return;
      double t = Math.min(1.0, this.moving / TRAVEL);
      this.line = this.from + (this.to - this.from) * easeInOut(t);
      if (t >= 1.0) {
         this.arrive();
         this.moving = -HOLD;
      }
   }

   /** The line is at an edge and one step fills the picture. On to the step after it, or back again after the last one. */
   private void arrive() {
      boolean forth = this.to < 0.5; // to the left: the later step is in sight
      if (forth && this.last < this.steps.size() - 1) {
         this.first++;
         this.last++;
      } else if (!forth && this.first > 0) {
         this.first--;
         this.last--;
      } else {
         forth = !forth;
      }
      this.from = this.line = forth ? 1.0 : 0.0;
      this.to = 1.0 - this.from;
   }

   /**
    * The two pictures beside each other and the line between them, the same in both looks; only the colors are the painter's. While they are read, their place, so that
    * nothing jumps when they come.
    */
   public void paintPictures(GuiGraphicsExtractor graphics, int x, int y, int width, int height, double alpha, int lineRgb, int waitingArgb) {
      List<Identifier> textures = this.textures();
      if (textures == null || textures.size() <= this.last) {
         graphics.fill(x, y, x + width, y + height, waitingArgb);
         return;
      }
      int w = PreviewList.WIDTH;
      int h = PreviewList.HEIGHT;
      int split = (int) Math.round(this.line * w);
      int white = argb(0xFFFFFF, alpha);
      graphics.pose().pushMatrix();
      graphics.pose().translate(x, y);
      graphics.pose().scale(width / (float) w, height / (float) h);
      if (split > 0) graphics.blit(GuiPipeline.TEXTURED, textures.get(this.first), 0, 0, 0, 0, split, h, split, h, w, h, white);
      if (split < w) graphics.blit(GuiPipeline.TEXTURED, textures.get(this.last), split, 0, split, 0, w - split, h, w - split, h, w, h, white);
      graphics.pose().popMatrix();
      // the line itself in units of the screen, so that it stays as thin at every size
      graphics.pose().pushMatrix();
      graphics.pose().translate(x + split * width / (float) w - 0.5F, y);
      graphics.fill(-1, 0, 0, height, argb(0x000000, alpha * 0.35));
      graphics.fill(1, 0, 2, height, argb(0x000000, alpha * 0.35));
      graphics.fill(0, 0, 1, height, argb(lineRgb, alpha));
      graphics.pose().popMatrix();
   }

   public void giveBack() {
      if (this.read != null) this.read.giveBack();
      this.read = null;
      this.setting = "";
      this.steps = List.of();
      this.level = 0;
      this.wanted = false;
   }

   private void restartLine() {
      this.first = 0;
      this.last = 1;
      this.line = 0.5;
      this.from = 0.5;
      this.to = 0.0; // the later step first: what the setting does
      this.moving = -HOLD * 0.6;
      this.held = false;
   }

   private static String stepName(String step) {
      return switch (step) {
         case "off" -> CommonComponents.OPTION_OFF.getString();
         case "on" -> CommonComponents.OPTION_ON.getString();
         default -> Component.translatable("uranium.preview." + step).getString();
      };
   }

   static double smooth(double t) {
      return t * t * (3 - 2 * t);
   }

   private static double easeInOut(double t) {
      return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
   }

   static int argb(int rgb, double alpha) {
      return (int) Math.round(Math.clamp(alpha, 0.0, 1.0) * 255) << 24 | rgb & 0xFFFFFF;
   }

   /** Reading the pictures and giving them back. The game's is GamePictures; tests count. */
   public interface Pictures {
      Read read(String setting, List<String> files);

      interface Read {
         /** The textures of the files in their order, null while they are read. */
         @Nullable List<Identifier> textures();

         boolean failed();

         void giveBack();
      }
   }
}
