package dev.uranium.client.menu.preview;

import java.util.List;
import java.util.function.IntUnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Where the preview stands, in steps that are the same in both looks: the large picture beside the columns of settings (place), on the
 * side of the chosen row's column, else on the other side, never over a row, a button, the title, the scroll marks or the description at the bottom;
 * else a smaller one down to the smallest that can still be read (small); else the description alone, the page as it is. All in units of the GUI. Without Minecraft, so that a test can try every size.
 */
public final class PreviewLayout {
   /** Between the columns and the picture, and between the picture and the edge of the screen. */
   public static final int GAP = 16;
   /** The scroll marks sit 10 from the right edge. */
   public static final int RIGHT_EDGE = 14;
   /** Narrower, and nothing can be seen in the picture. */
   public static final int SMALLEST = 120;
   /** Wider only blurs it: the pictures have 320 pixels. */
   public static final int LARGEST = 200;
   /** Picture, gap, the names of the steps, gap, the description. */
   public static final int UNDER_PICTURE = 4;
   public static final int NAMES = 9;
   public static final int BEFORE_TEXT = 7;
   public static final int TEXT_LINE = 10;
   /** Every row has its dot 11 to its left. */
   public static final int DOT = 12;

   private PreviewLayout() {
   }

   public record Rect(int left, int top, int right, int bottom) {
      public boolean overlaps(Rect other) {
         return this.left < other.right && other.left < this.right && this.top < other.bottom && other.top < this.bottom;
      }
   }

   public record Box(int x, int y, int width, int pictureHeight, int height) {
      public Rect rect() {
         return new Rect(this.x, this.y, this.x + this.width, this.y + this.height);
      }

      public int namesY() {
         return this.y + this.pictureHeight + UNDER_PICTURE;
      }

      public int textY() {
         return this.namesY() + NAMES + BEFORE_TEXT;
      }
   }

   /**
    * row: the chosen setting. rows: all rows that scroll, the chosen one too, wherever they are now. taken: everything else drawn on the page that the
    * picture must leave free (buttons that stay, the title). viewTop and viewBottom: where the rows can be seen. textLines: how many lines the description
    * needs at a width.
    */
   public static @Nullable Box place(int screenWidth, int viewTop, int viewBottom, Rect row, List<Rect> rows, List<Rect> taken, IntUnaryOperator textLines) {
      if (row.top() < viewTop || row.bottom() > viewBottom) return null; // scrolled out of sight
      int columnsLeft = row.left();
      int columnsRight = row.right();
      for (Rect r : rows) {
         columnsLeft = Math.min(columnsLeft, r.left());
         columnsRight = Math.max(columnsRight, r.right());
      }
      columnsLeft -= DOT;
      boolean leftFirst = (row.left() + row.right()) / 2 < screenWidth / 2;
      for (int side = 0; side < 2; side++) {
         boolean left = leftFirst == (side == 0);
         int room = left ? columnsLeft - 2 * GAP : screenWidth - RIGHT_EDGE - GAP - (columnsRight + GAP);
         int width = Math.min(LARGEST, room);
         if (width < SMALLEST) continue;
         int pictureHeight = pictureHeight(width);
         int height = pictureHeight + UNDER_PICTURE + NAMES + BEFORE_TEXT + textLines.applyAsInt(width) * TEXT_LINE;
         if (height > viewBottom - viewTop) continue;
         int x = left ? columnsLeft - GAP - width : columnsRight + GAP;
         int y = Math.clamp(row.top(), viewTop, viewBottom - height);
         Box box = new Box(x, y, width, pictureHeight, height);
         if (isFree(box.rect(), rows, taken)) return box;
      }
      return null;
   }

   /** The smaller picture, where there is no room beside: at most this wide, so that most of the view stays free. */
   public static final int SMALL_WIDTH = 128;
   /** The smallest picture that can still be read, 96 x 54; smaller, and only the description is left. The same in both looks. */
   public static final int READABLE = 96;
   /** Around the small picture and its names: the black that hides the rows under it. */
   public static final int SMALL_PAD = 4;

   /**
    * The second step, where there is no room beside the columns: a smaller picture with the names of the steps under it, on black, at the bottom of the
    * view, just above the description, which stays where the page has it. With two columns it stands in the other column than the chosen row, so that
    * the chosen column stays whole; with one, in the middle, and at the top of the view instead if the chosen row is under it. As wide as the room lets
    * it, from SMALL_WIDTH down to READABLE, its proportions kept; nowhere if even that would cover the row or leave the view. It covers rows but moves
    * none: the view, the scrolling and the description stay as the page has them. bottom: where the box ends, the same for every setting of the page
    * (smallBottom).
    */
   public static @Nullable Box small(int screenWidth, int viewTop, int bottom, Rect row, List<Rect> rows) {
      int left = Integer.MAX_VALUE;
      int right = Integer.MIN_VALUE;
      for (Rect r : rows) {
         if (r.left() - DOT < row.right() && row.left() - DOT < r.right()) continue; // the chosen row's column
         left = Math.min(left, r.left() - DOT);
         right = Math.max(right, r.right());
      }
      boolean otherColumn = left < right;
      int roomWide = (otherColumn ? right - left : screenWidth - 2 * GAP) - 2 * SMALL_PAD;
      int roomHigh = bottom - viewTop - 2 * SMALL_PAD - UNDER_PICTURE - NAMES;
      int most = Math.min(SMALL_WIDTH, Math.min(roomWide, roomHigh * PreviewList.WIDTH / PreviewList.HEIGHT));
      int middle = otherColumn ? (left + right) / 2 : screenWidth / 2;
      for (int width = most; width >= READABLE; width--) {
         int pictureHeight = pictureHeight(width);
         int height = pictureHeight + UNDER_PICTURE + NAMES;
         int x = middle - width / 2;
         Box below = new Box(x, bottom - SMALL_PAD - height, width, pictureHeight, height);
         if (padded(below).top() >= viewTop && !padded(below).overlaps(row)) return below;
         Box above = new Box(x, viewTop + SMALL_PAD, width, pictureHeight, height);
         if (padded(above).bottom() <= bottom && !padded(above).overlaps(row)) return above;
      }
      return null;
   }

   /** Always 320 x 180 in proportion, rounded. */
   public static int pictureHeight(int width) {
      return Math.round(width * PreviewList.HEIGHT / (float) PreviewList.WIDTH);
   }

   /**
    * Where the small box ends: above the description at the bottom as the longest description among the settings with pictures needs it (the page
    * gives two lines room below its view and takes 10 more for each further line), so that the box stays put from one setting to the next.
    */
   public static int smallBottom(int frameViewBottom, int mostLines) {
      return frameViewBottom - Math.max(0, mostLines - 2) * TEXT_LINE;
   }

   /** The small box with its black around it, as it covers the page. */
   public static Rect padded(Box box) {
      return new Rect(box.x() - SMALL_PAD, box.y() - SMALL_PAD, box.x() + box.width() + SMALL_PAD, box.y() + box.height() + SMALL_PAD);
   }

   static boolean isFree(Rect box, List<Rect> rows, List<Rect> taken) {
      for (Rect r : rows) if (box.overlaps(new Rect(r.left() - DOT, r.top(), r.right(), r.bottom()))) return false;
      for (Rect r : taken) if (box.overlaps(r)) return false;
      return true;
   }
}
