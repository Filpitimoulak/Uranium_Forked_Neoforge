package dev.uranium.client.menu.preview;

import dev.uranium.client.menu.layout.Frame;
import dev.uranium.client.menu.paint.Canvas;
import dev.uranium.client.menu.state.Menu;
import dev.uranium.client.menu.text.Lines;
import dev.uranium.client.menu.text.TextWidth;
import dev.uranium.client.menu.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/**
 * The preview on Uranium's own pages (Page, PagePainter): beside the columns of settings, the names of the two steps under the picture
 * and the description under them, in the page's own letters and greens. The page leaves out its description at the bottom meanwhile, and the rows keep the
 * whole view (Menu.showTipElsewhere), so that its edge doesn't move from one setting to the next. Without room (PreviewLayout) nothing is drawn and the page
 * stays as it was.
 * <p>
 * The steps are the same as in Minecraft's look: where there is no room beside the columns, a smaller picture with the names of
 * its steps on black at the bottom of the view (PreviewLayout.small), over rows of the other column, as large as the room lets it down to the smallest
 * that can still be read; the description stays at the bottom of the page, and the view with it. The mouse can't hold its line there, as it would choose
 * the row under the picture. Without room for that either, the description alone at the bottom, the page as it was. Worked out anew in every frame from
 * the page as it is laid out then, so a window or GUI scale changed while the preview is open moves it at once.
 * <p>
 * Chosen is the row that has the focus, as on Minecraft's pages: the mouse is over it, or the keyboard or a controller moved the focus to it. The focus a
 * page gives itself when it opens (Distant Land on its page) doesn't count until the player moves, so nothing is read before.
 */
public final class UraniumLook {
   private static final int NAME_RGB = 0x69BD54; // as the names of the rows
   private static final int TEXT_RGB = 0x4B8A3C; // as the description at the bottom
   private static final int LINE_RGB = 0xF0FFE8;
   private static final int WAITING_RGB = 0x1D4A14;
   /** The frame around the small picture, as the dark green of the page's scroll marks. */
   private static final int FRAME_RGB = 0x1D4A14;
   /** Whether the box is the smaller one. */
   private static boolean small;
   private static @Nullable Menu menu;
   /** The row the page chose itself when it opened, and whether the player has chosen since. */
   private static @Nullable String opening;
   private static boolean touched;
   /** Where the mouse was in the last frame, in units of the GUI. */
   private static double mouseX = Double.NaN;
   private static double mouseY = Double.NaN;
   private static double seconds;
   private static PreviewLayout.@Nullable Box box;
   /** The window of the last frame, in units of the GUI. */
   private static @Nullable Frame frame;
   private static List<String> text = List.of();

   private UraniumLook() {
   }

   /** Before the page paints: what is chosen, and where the preview goes. passed: seconds since the last frame. */
   public static void before(TextWidth font, Menu page, double passed) {
      if (!Preview.isOn()) return;
      if (menu != page) {
         menu = page;
         box = null;
         opening = page.focused() == null ? "" : page.focused().id();
         touched = false;
      }
      seconds = passed;
      Preview preview = Preview.of(page, true);
      boolean resized = !page.frame().equals(frame);
      frame = page.frame();
      if (resized && page.isTipElsewhere() && page.focused() != null) {
         // the page made its rows fit the new window as if the description weren't at its bottom; it may stand there again now, so the row goes above it
         page.showTipElsewhere(false);
         page.focusQuietly(page.focused().id());
      }
      try {
         Widget focused = page.focused();
         if (focused != null && (!focused.id().equals(opening) || isOver(focused))) touched = true;
         String chosen = !touched || focused == null || preview.stepsOf(focused.id()).isEmpty() || focused.tip().isEmpty() ? null : focused.id();
         PreviewLayout.Box place = null;
         List<String> lines = List.of();
         boolean isSmall = false;
         if (chosen != null) {
            String tip = focused.tip();
            place = place(page, focused, width -> Lines.paragraphs(tip, width, font).size());
            if (place != null) {
               lines = Lines.paragraphs(tip, place.width(), font);
            } else {
               place = small(page, focused, preview, font);
               isSmall = place != null;
            }
         }
         preview.advance(seconds, chosen, place != null);
         if (resized && !preview.isWanted()) {
            // its place belongs to the window as it was: gone at once instead of softly
            preview.giveBack();
            box = null;
            small = false;
         }
         if (preview.isWanted()) {
            // leaving, the box stays where it was until it is gone
            box = place;
            text = lines;
            small = isSmall;
         } else if (preview.level() <= 0) {
            box = null;
            small = false;
         }
         page.showTipElsewhere(hidesTip(page));
      } catch (RuntimeException | LinkageError e) {
         away(page);
         Preview.stop(e);
      }
   }

   /** The page leaves out its description at the bottom while the preview shows it. A notice stays. */
   private static boolean hidesTip(Menu page) {
      Preview preview = Preview.on(page);
      return preview != null && preview.level() > 0 && page.notice().isEmpty() && !small;
   }

   /** Whether the preview stands as the smaller one, for tests. */
   public static boolean isSmall() {
      return small;
   }

   /** The names and the description, painted with the page in its own letters. */
   public static void text(Canvas canvas, Menu page) {
      Preview preview = Preview.on(page);
      if (preview == null || box == null || preview.level() <= 0) return;
      double alpha = Preview.smooth(preview.level());
      if (small) {
         // over the rows: black under the picture and its names, with the page's dark green around
         PreviewLayout.Rect around = PreviewLayout.padded(box);
         canvas.fill(around.left(), around.top(), around.right() - around.left(), around.bottom() - around.top(), 0x000000, alpha);
         canvas.frame(around.left(), around.top(), around.right() - around.left(), around.bottom() - around.top(), FRAME_RGB, alpha);
      }
      List<String> names = preview.names(box.width(), canvas.font()::of);
      canvas.text(names.get(0), box.x(), box.namesY(), NAME_RGB, alpha);
      String last = names.get(1);
      canvas.text(last, box.x() + box.width() - canvas.font().of(last), box.namesY(), NAME_RGB, alpha);
      for (int i = 0; i < text.size(); i++) {
         canvas.text(text.get(i), box.x(), box.textY() + i * PreviewLayout.TEXT_LINE, TEXT_RGB, alpha);
      }
   }

   /** The pictures and the line, over what the page painted. */
   public static void pictures(GuiGraphicsExtractor graphics, Menu page) {
      pointer(graphics.mouseX(), graphics.mouseY());
      Preview preview = Preview.on(page);
      if (preview == null || box == null || preview.level() <= 0) return;
      try {
         double alpha = Preview.smooth(preview.level());
         boolean over = graphics.mouseX() >= box.x() && graphics.mouseX() < box.x() + box.width() && graphics.mouseY() >= box.y() && graphics.mouseY() < box.y() + box.pictureHeight();
         if (preview.textures() != null) preview.moveLine(seconds, over && !small ? (graphics.mouseX() + 0.5 - box.x()) / box.width() : Double.NaN, page.session().hasMotion());
         preview.paintPictures(graphics, box.x(), box.y(), box.width(), box.pictureHeight(), alpha, LINE_RGB, Preview.argb(WAITING_RGB, alpha * 0.5));
      } catch (RuntimeException | LinkageError e) {
         away(page);
         Preview.stop(e);
      }
   }

   /** Where the preview stands now, for tests; null without room. */
   public static PreviewLayout.@Nullable Box box() {
      return box;
   }

   /** The description beside the picture, for tests. */
   public static List<String> lines() {
      return text;
   }

   /** Where the mouse is, in units of the GUI. */
   public static void pointer(double x, double y) {
      mouseX = x;
      mouseY = y;
   }

   /** The page is gone: the pictures go with it. */
   public static void away(Menu page) {
      if (menu == page) {
         Preview.away(page);
         page.showTipElsewhere(false);
         menu = null;
         box = null;
         small = false;
      }
   }

   private static boolean isOver(Widget widget) {
      return mouseX >= widget.x() && mouseX < widget.right() && mouseY >= widget.y() && mouseY < widget.bottom();
   }

   private static PreviewLayout.@Nullable Box place(Menu page, Widget row, IntUnaryOperator lines) {
      List<PreviewLayout.Rect> rows = new ArrayList<>();
      List<PreviewLayout.Rect> taken = new ArrayList<>();
      for (Widget widget : page.widgets()) {
         PreviewLayout.Rect rect = new PreviewLayout.Rect(widget.x(), widget.y(), widget.right(), widget.bottom());
         (widget.isFixed() ? taken : rows).add(rect);
      }
      int width = page.frame().width();
      // a notice stays at the bottom with its own lines; the description goes beside the picture, so its length doesn't count
      int bottom = page.notice().isEmpty() ? page.frame().viewBottom() : page.viewBottom();
      taken.add(new PreviewLayout.Rect(0, 0, width, page.frame().viewTop() - 8)); // the title
      taken.add(new PreviewLayout.Rect(0, bottom + 4, width, page.frame().height())); // description, buttons
      return PreviewLayout.place(width, page.frame().viewTop(), bottom, new PreviewLayout.Rect(row.x(), row.y(), row.right(), row.bottom()), rows, taken, lines);
   }

   /** The smaller one: above the description at the bottom, as low as the longest description of a setting with pictures on this page lets it. */
   private static PreviewLayout.@Nullable Box small(Menu page, Widget row, Preview preview, TextWidth font) {
      if (row.y() < page.frame().viewTop() || row.bottom() > page.viewBottom()) return null; // scrolled out of sight
      List<PreviewLayout.Rect> rows = new ArrayList<>();
      int most = 2 + Math.max(2, (page.frame().viewHeight() - 60) / 10); // as Menu.tipLines cuts it
      int longest = 0;
      for (Widget widget : page.widgets()) {
         if (widget.isFixed()) continue;
         rows.add(new PreviewLayout.Rect(widget.x(), widget.y(), widget.right(), widget.bottom()));
         if (!preview.stepsOf(widget.id()).isEmpty() && !widget.tip().isEmpty()) {
            longest = Math.max(longest, Math.min(most, Lines.paragraphs(widget.tip(), page.frame().width() - 24, font).size()));
         }
      }
      int bottom = Math.min(PreviewLayout.smallBottom(page.frame().viewBottom(), longest), page.viewBottom());
      return PreviewLayout.small(page.frame().width(), page.frame().viewTop(), bottom, new PreviewLayout.Rect(row.x(), row.y(), row.right(), row.bottom()), rows);
   }
}
