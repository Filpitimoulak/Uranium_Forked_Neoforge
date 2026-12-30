package dev.uranium.client.menu.preview;

import dev.uranium.client.menu.page.MenuSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

/**
 * The preview on the pages in Minecraft's look (PreviewedScreen). It is a tooltip as Minecraft draws them, with Minecraft's own background, frame, font and
 * colors: the two pictures with the line, the names of the steps in gray, then the description in white, the same words as the row's own tooltip, which it
 * replaces. Where it stands, and how large the picture is, is PlainRoom's, worked out anew in every frame.
 * <p>
 * A row is chosen when Minecraft shows its tooltip (WidgetTooltipHolder): the mouse over it, or its focus from the keyboard or a controller. Settings that
 * aren't in previews.txt keep their description alone, near the mouse as in Minecraft, but never over the Done button or out of the window.
 */
public final class MinecraftLook {
   private static final int NAME_ARGB = 0xFFAAAAAA; // ChatFormatting.GRAY, as the quieter lines of Minecraft's tooltips
   private static final int LINE_RGB = 0xFFFFFF;
   private static final int WAITING_ARGB = 0x30FFFFFF;
   /** What was shown in the last frame. */
   private static @Nullable Chosen shown;
   private static long lastNanos;

   private MinecraftLook() {
   }

   private record Chosen(AbstractWidget widget, String setting, ScreenRectangle row, boolean byMouse, List<Component> text, PlainRoom.Place place, int rowsRight) {
      /** The way from the row's list over to the picture beside it, and the picture: while the mouse is there, the row stays chosen. */
      boolean keeps(int mouseX, int mouseY) {
         if (this.place.kind() != PlainRoom.Kind.BESIDE) return false;
         int top = Math.min(this.row.top(), this.place.y() - PlainRoom.FRAME);
         int bottom = Math.max(this.row.bottom(), this.place.y() + this.place.height() + PlainRoom.FRAME);
         return mouseX >= this.rowsRight && mouseX < this.place.x() + this.place.width() + PlainRoom.FRAME && mouseY >= top && mouseY < bottom;
      }
   }

   /** Minecraft's own rule for showing a widget's tooltip, WidgetTooltipHolder.refreshTooltipForNextRenderPass. */
   public static boolean isChosen(boolean hovered, boolean focused, boolean keyboard) {
      return hovered || focused && keyboard;
   }

   /** The row whose tooltip Minecraft shows in this frame, if there is room; as in Minecraft, the keyboard's focus goes before the mouse. */
   private static @Nullable Chosen chosen(Screen screen, OptionsList list, Map<AbstractWidget, String> settings) {
      boolean keyboard = Minecraft.getInstance().getLastInputType().isKeyboard();
      Chosen chosen = null;
      for (ContainerObjectSelectionList.Entry<?> row : list.children()) {
         if (!isInSight(list, row)) continue;
         for (GuiEventListener child : row.children()) {
            if (!(child instanceof AbstractWidget widget)) continue;
            Tooltip tooltip = widget.tooltip.get();
            if (tooltip == null || !isChosen(widget.isHovered(), widget.isFocused(), keyboard)) continue;
            boolean byMouse = widget.isHovered() && !(widget.isFocused() && keyboard);
            Chosen now = choose(screen, list, widget, settings.getOrDefault(widget, ""), widget.getRectangle(), byMouse, tooltip.messages);
            if (now != null && (chosen == null || !byMouse)) chosen = now;
         }
      }
      return chosen;
   }

   /** Whether Minecraft has drawn the row in this frame (AbstractSelectionList.extractListItems): one that is scrolled away keeps its last place and state. */
   private static boolean isInSight(OptionsList list, AbstractWidget widget) {
      for (ContainerObjectSelectionList.Entry<?> entry : list.children()) {
         if (entry.children().contains(widget)) return isInSight(list, entry);
      }
      return false;
   }

   private static boolean isInSight(OptionsList list, ContainerObjectSelectionList.Entry<?> row) {
      return row.getY() + row.getHeight() >= list.getY() && row.getY() <= list.getBottom();
   }

   /** The place for a row, from the window, the list and the row as they are in this frame: a new size or GUI scale moves the box at once. Null without room. */
   private static @Nullable Chosen choose(Screen screen, OptionsList list, AbstractWidget widget, String setting, ScreenRectangle row, boolean byMouse, List<Component> text) {
      Minecraft minecraft = Minecraft.getInstance();
      double mouseX = byMouse ? minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) : Double.NaN;
      double mouseY = byMouse ? minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) : Double.NaN;
      IntUnaryOperator lines = width -> lines(minecraft.font, text, width).size();
      PlainRoom.Place place;
      if (Preview.of(screen, false).stepsOf(setting).isEmpty()) {
         int widest = lines(minecraft.font, text, PlainRoom.TOOLTIP_WIDTH).stream().mapToInt(minecraft.font::width).max().orElse(0);
         place = PlainRoom.placeText(screen.width, screen.height, list.getY(), list.getBottom(), list.getRowLeft(), list.getRowRight(), row.top(), row.bottom(),
            mouseX, mouseY, lines, widest);
      } else {
         place = PlainRoom.place(screen.width, screen.height, list.getY(), list.getBottom(), list.getRowLeft(), list.getRowRight(), row.top(), row.bottom(),
            mouseX, mouseY, lines);
      }

      return place.kind() == PlainRoom.Kind.NONE ? null : new Chosen(widget, setting, row, byMouse, text, place, list.getRowRight());
   }

   /**
    * After the page's own drawing and before Minecraft draws the frame's tooltip: finds the chosen row and hands the preview to Minecraft as that tooltip,
    * in place of the row's own of text alone. Without pictures or room Minecraft's stays. settings: the rows that can have pictures.
    */
   static void paint(Screen screen, @Nullable OptionsList list, Map<AbstractWidget, String> settings, GuiGraphicsExtractor graphics) {
      if (list == null || !Preview.isOn()) return;
      try {
         int mouseX = graphics.mouseX();
         int mouseY = graphics.mouseY();
         Chosen now = chosen(screen, list, settings);
         if (now == null && shown != null && shown.place().kind() == PlainRoom.Kind.BESIDE && isInSight(list, shown.widget())) {
            // the mouse on the picture keeps the row chosen, at the place it has now: the window or the list may have moved since the last frame
            Chosen anew = choose(screen, list, shown.widget(), shown.setting(), shown.widget().getRectangle(), true, shown.text());
            if (anew != null && anew.keeps(mouseX, mouseY)) now = anew;
         }
         // nothing chosen and nothing read: nothing to do
         Preview preview = now == null ? Preview.on(screen) : Preview.of(screen, false);
         long nanos = System.nanoTime();
         double seconds = lastNanos == 0 ? 0 : Math.min(0.05, (nanos - lastNanos) / 1e9);
         lastNanos = nanos;
         if (preview == null) return;
         boolean hasPicture = now != null && now.place().pictureWidth() > 0;
         // room for the description alone: the pictures aren't read, and those that are there are given back with the page or the next one that has room
         preview.advance(seconds, now == null ? null : now.setting(), hasPicture);
         if (now == null || hasPicture && !preview.isWanted()) {
            shown = null;
            return;
         }
         PlainRoom.Place place = now.place();
         if (hasPicture && preview.textures() != null) {
            preview.moveLine(seconds, place.isOverPicture(mouseX, mouseY) ? (mouseX + 0.5 - place.pictureX()) / place.pictureWidth() : Double.NaN, MenuSettings.hasAnimation());
         }
         Font font = Minecraft.getInstance().font;
         List<ClientTooltipComponent> parts = new ArrayList<>();
         if (hasPicture) parts.add(new PictureTip(preview, place.width(), place.pictureWidth(), place.pictureHeight()));
         for (FormattedCharSequence line : lines(font, now.text(), place.width())) parts.add(ClientTooltipComponent.create(line));
         graphics.setTooltipForNextFrameInternal(font, parts, mouseX, mouseY, positioner(place), null, true, 0);
         shown = now;
      } catch (RuntimeException | LinkageError e) {
         away(screen);
         Preview.stop(e);
      }
   }

   /** The page is gone (OptionsSubScreen.removed): the pictures go with it. */
   public static void away(Screen screen) {
      Preview.away(screen);
      shown = null;
   }

   /** The description broken at a width, as Minecraft's tooltip breaks it (Tooltip.splitTooltip). */
   private static List<FormattedCharSequence> lines(Font font, List<Component> text, int width) {
      List<FormattedCharSequence> lines = new ArrayList<>();
      for (Component paragraph : text) lines.addAll(font.split(paragraph, width));
      return lines;
   }

   /**
    * Where Minecraft draws the box: where PlainRoom put it, beside the list or in the window. Not Minecraft's own positioners for the row's tooltip
    * (MenuTooltipPositioner, BelowOrAboveWidgetTooltipPositioner): where there is no room below the row they put it above, also out of the window.
    * Public, so that a test can ask it as Minecraft does.
    */
   public static ClientTooltipPositioner positioner(PlainRoom.Place place) {
      return (screenWidth, screenHeight, mouseX, mouseY, width, height) -> new Vector2i(place.x(), place.y());
   }

   /** The pictures with the line, and the names of the two steps under them; the first part of the tooltip. The picture in the middle of its width. */
   private record PictureTip(Preview preview, int width, int pictureWidth, int pictureHeight) implements ClientTooltipComponent {
      @Override
      public int getHeight(Font font) {
         return this.pictureHeight + PlainRoom.NAMES;
      }

      @Override
      public int getWidth(Font font) {
         return this.width;
      }

      @Override
      public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
         int namesY = y + this.pictureHeight + 3;
         int left = x + (this.width - this.pictureWidth) / 2;
         List<String> names = this.preview.names(this.pictureWidth, font::width);
         graphics.text(font, names.get(0), left, namesY, NAME_ARGB, true);
         String last = names.get(1);
         graphics.text(font, last, left + this.pictureWidth - font.width(last), namesY, NAME_ARGB, true);
      }

      @Override
      public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
         this.preview.paintPictures(graphics, x + (this.width - this.pictureWidth) / 2, y, this.pictureWidth, this.pictureHeight, 1.0, LINE_RGB, WAITING_ARGB);
      }
   }
}
