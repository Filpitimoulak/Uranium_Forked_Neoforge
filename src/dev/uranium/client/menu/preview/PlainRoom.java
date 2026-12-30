package dev.uranium.client.menu.preview;

import java.util.function.IntUnaryOperator;

/**
 * Where the preview stands on the pages in Minecraft's look. All in units of the GUI, without
 * Minecraft, so that a test can try every window and GUI scale. Minecraft's list of options stays where Minecraft puts it, in the middle, with
 * its title and Done button: nothing on the page moves for the preview, whichever row is chosen. The steps are the same as in Uranium's look:
 * <ol>
 * <li><b>Beside:</b> the large picture right of the list and its scroll bar, as wide as there is room (120 to 200), within the list's height, at the
 * height of the chosen row. It covers nothing, and the mouse can go over to the picture and hold the line.</li>
 * <li><b>In a tooltip:</b> without room beside, a box drawn as Minecraft's tooltips are, as wide as they break their lines (170): the picture as wide as
 * the room lets it, from 170 down to the smallest that can still be read (96), then the description alone. Where that doesn't fit at 170 because the
 * description is long or the window is low, the same in a wider box with fewer lines. Not where Minecraft would put the row's
 * tooltip (it puts it above the row where there is no room below, and leaves the window at the top): the box stays whole inside the window and off the
 * chosen row and the Done button, below or above the row, or beside the list; of those places the one that covers the least of the list, then the one nearest
 * the mouse.</li>
 * <li><b>None:</b> where not even the description fits so, Minecraft's own tooltip of the row, as without the preview: with
 * descriptions of 400 letters this happens in no window from 640 x 480 on.</li>
 * </ol>
 * Everything comes from the size of the window in this frame, so a window or GUI scale changed while the preview is open moves it at once. The list is not
 * moved to the left to make room: Minecraft's title and Done button stay in the middle, so the page would stand crooked.
 */
public final class PlainRoom {
   /** AbstractSelectionList.scrollBarX: the scroll bar starts 6 + 2 right of the rows and is 6 wide. */
   public static final int SCROLL_BAR = 14;
   /** TooltipRenderUtil: 3 of padding and the frame around what a tooltip holds. */
   public static final int FRAME = 4;
   /** Between the scroll bar and the frame, and between the frame and the edge of the window beside the list. */
   public static final int GAP = 6;
   /** Between the tooltip's frame and the edge of the window, and between it and the chosen row. */
   public static final int EDGE = 2;
   public static final int SMALLEST = PreviewLayout.SMALLEST;
   public static final int LARGEST = PreviewLayout.LARGEST;
   public static final int READABLE = PreviewLayout.READABLE;
   /** The Done button (OptionsSubScreen.addFooter): so wide and high, in the middle under the list. */
   public static final int DONE_WIDTH = 200;
   public static final int DONE_HEIGHT = 20;
   /** Tooltip.MAX_WIDTH: Minecraft's tooltips break their lines at 170. */
   public static final int TOOLTIP_WIDTH = 170;
   /** Wider boxes for long descriptions grow by this much. */
   private static final int WIDER = 20;
   /** Under the picture: a gap, the names of the steps, a gap. */
   public static final int NAMES = 3 + 9 + 4;
   /** ClientTextTooltip: one line of a tooltip. */
   public static final int LINE = 10;
   /** Minecraft's tooltip is 2 lower than its parts together (GuiGraphicsExtractor.tooltip). */
   public static final int TOOLTIP_LESS = 2;

   private PlainRoom() {
   }

   public enum Kind {
      BESIDE, TOOLTIP, NONE
   }

   /**
    * What the box holds, without its frame: picture, names, description. x and y: where its inside begins. width: as wide as the description breaks; the
    * picture is pictureWidth of it, in the middle, 0 for the description alone.
    */
   public record Place(Kind kind, int x, int y, int width, int pictureWidth, int pictureHeight, int height) {
      static final Place NONE = new Place(Kind.NONE, 0, 0, 0, 0, 0, 0);

      /** With the frame, as it covers the page. */
      public boolean covers(int left, int top, int right, int bottom) {
         return this.x - FRAME < right && left < this.x + this.width + FRAME && this.y - FRAME < bottom && top < this.y + this.height + FRAME;
      }

      public boolean isOverPicture(int mouseX, int mouseY) {
         return this.kind == Kind.BESIDE && mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.pictureHeight;
      }

      /** Where the picture begins. */
      public int pictureX() {
         return this.x + (this.width - this.pictureWidth) / 2;
      }

      /** What Minecraft's tooltip is high, which draws both: its parts together, less 2. */
      public int drawnHeight() {
         return this.height - TOOLTIP_LESS;
      }
   }

   /**
    * screenWidth, screenHeight: the window. listTop, listBottom: where the list is, between title and Done. rowsLeft, rowsRight: the edges of the rows
    * (OptionsList.getRowLeft and getRowRight). rowTop, rowBottom: the chosen row. mouseX, mouseY: the mouse, NaN when the row was chosen with the keyboard
    * or a controller. textLines: how many lines the description needs at a width.
    */
   public static Place place(int screenWidth, int screenHeight, int listTop, int listBottom, int rowsLeft, int rowsRight, int rowTop, int rowBottom,
      double mouseX, double mouseY, IntUnaryOperator textLines) {
      int x = rowsRight + SCROLL_BAR + GAP + FRAME;
      int width = Math.min(LARGEST, screenWidth - GAP - FRAME - x);
      if (width >= SMALLEST) {
         int pictureHeight = PreviewLayout.pictureHeight(width);
         int height = pictureHeight + NAMES + textLines.applyAsInt(width) * LINE;
         if (height + 2 * FRAME <= listBottom - listTop) {
            int y = Math.clamp(rowTop, listTop + FRAME, listBottom - FRAME - height);
            return new Place(Kind.BESIDE, x, y, width, width, pictureHeight, height);
         }
      }
      Room room = new Room(screenWidth, screenHeight, listTop, listBottom, rowsLeft, rowsRight, rowTop, rowBottom, mouseX, mouseY);
      int widest = screenWidth - 2 * EDGE - 2 * FRAME;
      for (int boxWidth = TOOLTIP_WIDTH; boxWidth <= widest; boxWidth = wider(boxWidth, widest)) {
         int text = textLines.applyAsInt(boxWidth) * LINE;
         for (int pictureWidth = TOOLTIP_WIDTH; pictureWidth >= READABLE; pictureWidth--) {
            int pictureHeight = PreviewLayout.pictureHeight(pictureWidth);
            Place place = room.tooltip(boxWidth, pictureWidth, pictureHeight, pictureHeight + NAMES + text);
            if (place != null) return place;
         }
      }
      return alone(room, textLines);
   }

   /**
    * A description without pictures: as Minecraft would put it, a little right of the mouse or at the left of the row for the keyboard, and below the row, else
    * above it; only never over the Done button or out of the window. Where that has no room, wherever the description alone of a setting with pictures would
    * stand. naturalWidth: its widest line when it is broken at 170.
    */
   public static Place placeText(int screenWidth, int screenHeight, int listTop, int listBottom, int rowsLeft, int rowsRight, int rowTop, int rowBottom,
      double mouseX, double mouseY, IntUnaryOperator textLines, int naturalWidth) {
      Room room = new Room(screenWidth, screenHeight, listTop, listBottom, rowsLeft, rowsRight, rowTop, rowBottom, mouseX, mouseY);
      Place near = room.near(naturalWidth, textLines.applyAsInt(TOOLTIP_WIDTH) * LINE);
      return near != null ? near : alone(room, textLines);
   }

   private static Place alone(Room room, IntUnaryOperator textLines) {
      int widest = room.screenWidth - 2 * EDGE - 2 * FRAME;
      for (int boxWidth = Math.min(TOOLTIP_WIDTH, widest); boxWidth <= widest; boxWidth = wider(boxWidth, widest)) {
         Place alone = room.tooltip(boxWidth, 0, 0, textLines.applyAsInt(boxWidth) * LINE);
         if (alone != null) return alone;
      }
      return Place.NONE;
   }

   /** The next width to try; the last one is all the window has, after that one more than it. */
   private static int wider(int boxWidth, int widest) {
      return boxWidth == widest ? widest + 1 : Math.min(boxWidth + WIDER, widest);
   }

   /** Where the Done button begins, in a window so high with a list that ends there. */
   public static int doneTop(int screenHeight, int listBottom) {
      return listBottom + (screenHeight - listBottom - DONE_HEIGHT) / 2;
   }

   /** The tooltip's places for one size of box. */
   private record Room(int screenWidth, int screenHeight, int listTop, int listBottom, int rowsLeft, int rowsRight, int rowTop, int rowBottom,
      double mouseX, double mouseY) {
      /** Beside the mouse, or at the left of the row for the keyboard. Null without room below and above the row. */
      Place near(int width, int height) {
         int boxWidth = width + 2 * FRAME;
         int boxHeight = height - TOOLTIP_LESS + 2 * FRAME;
         if (boxWidth + 2 * EDGE > this.screenWidth) return null;
         int left = Math.clamp((int) (Double.isNaN(this.mouseX) ? this.rowsLeft : this.mouseX + 12) - FRAME, EDGE, this.screenWidth - EDGE - boxWidth);
         for (int top : new int[] {this.rowBottom + EDGE, this.rowTop - EDGE - boxHeight}) {
            if (top >= EDGE && top + boxHeight <= this.screenHeight - EDGE && !this.coversDone(left, top, boxWidth, boxHeight)) {
               return new Place(Kind.TOOLTIP, left + FRAME, top + FRAME, width, 0, 0, height);
            }
         }
         return null;
      }

      private boolean coversDone(int left, int top, int width, int height) {
         int doneTop = doneTop(this.screenHeight, this.listBottom);
         int doneLeft = (this.screenWidth - DONE_WIDTH) / 2;
         return overlap(left, top, width, height, doneLeft, doneTop, doneLeft + DONE_WIDTH, doneTop + DONE_HEIGHT) > 0;
      }

      Place tooltip(int width, int pictureWidth, int pictureHeight, int height) {
         int boxWidth = width + 2 * FRAME;
         int boxHeight = height - TOOLTIP_LESS + 2 * FRAME;
         if (boxWidth + 2 * EDGE > this.screenWidth || boxHeight + 2 * EDGE > this.screenHeight) return null;
         boolean byMouse = !Double.isNaN(this.mouseX);
         // as Minecraft: beside the mouse, or for the keyboard at the left of the row (BelowOrAboveWidgetTooltipPositioner)
         double anchorX = byMouse ? this.mouseX : this.rowsLeft;
         double anchorY = byMouse ? this.mouseY : (this.rowTop + this.rowBottom) / 2.0;
         int rightmost = this.screenWidth - EDGE - boxWidth;
         int[] lefts = {rightmost, EDGE, Math.clamp((int) anchorX + 12 - FRAME, EDGE, rightmost)};
         int[] tops = {this.rowBottom + EDGE, this.rowTop - EDGE - boxHeight};
         int besideTop = Math.clamp(this.rowTop - FRAME, EDGE, this.screenHeight - EDGE - boxHeight);
         int overDone = Math.max(EDGE, Math.min(besideTop, doneTop(this.screenHeight, this.listBottom) - EDGE - boxHeight));
         int bestLeft = 0;
         int bestTop = 0;
         long bestCover = Long.MAX_VALUE;
         double bestFar = Double.MAX_VALUE;
         // below or above the row, then beside the list on the right and on the left, at the row's height
         int[][] places = {
            {lefts[0], tops[0]}, {lefts[1], tops[0]}, {lefts[2], tops[0]}, {lefts[0], tops[1]}, {lefts[1], tops[1]}, {lefts[2], tops[1]},
            {rightmost, besideTop}, {EDGE, besideTop}, {rightmost, overDone}, {EDGE, overDone}
         };
         for (int[] p : places) {
            int left = p[0];
            int top = p[1];
            if (left < EDGE || top < EDGE || left + boxWidth > this.screenWidth - EDGE || top + boxHeight > this.screenHeight - EDGE) continue;
            if (overlap(left, top, boxWidth, boxHeight, this.rowsLeft, this.rowTop, this.rowsRight, this.rowBottom) > 0) continue;
            if (this.coversDone(left, top, boxWidth, boxHeight)) continue;
            long cover = overlap(left, top, boxWidth, boxHeight, this.rowsLeft, this.listTop, this.rowsRight + SCROLL_BAR, this.listBottom);
            double far = Math.hypot(left + boxWidth / 2.0 - anchorX, top + boxHeight / 2.0 - anchorY);
            if (cover < bestCover || cover == bestCover && far < bestFar - 0.5) {
               bestCover = cover;
               bestFar = far;
               bestLeft = left;
               bestTop = top;
            }
         }
         if (bestCover == Long.MAX_VALUE) return null;
         return new Place(Kind.TOOLTIP, bestLeft + FRAME, bestTop + FRAME, width, pictureWidth, pictureHeight, height);
      }
   }

   /** How much of a rectangle a box covers. */
   static long overlap(int left, int top, int width, int height, int otherLeft, int otherTop, int otherRight, int otherBottom) {
      long wide = Math.max(0, Math.min(left + width, otherRight) - Math.max(left, otherLeft));
      long high = Math.max(0, Math.min(top + height, otherBottom) - Math.max(top, otherTop));
      return wide * high;
   }
}
