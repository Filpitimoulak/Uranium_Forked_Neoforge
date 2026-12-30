package dev.uranium.client.menu.page;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.uranium.client.menu.layout.Arrangement;
import dev.uranium.client.menu.layout.Frame;
import dev.uranium.client.menu.preview.UraniumLook;
import dev.uranium.client.menu.state.Menu;
import dev.uranium.client.menu.widget.FigureView;
import dev.uranium.client.menu.widget.KeyBind;
import dev.uranium.client.menu.widget.MenuItem;
import dev.uranium.client.menu.widget.Sound;
import dev.uranium.client.menu.widget.TextField;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.IMEPreeditOverlay;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public abstract class Page extends Screen {
   private static final int BLACK = -16777216;
   private static final int LINE = 9;
   private static final int TITLE_MARGIN = 12;
   protected final @Nullable Screen parent;
   protected final Menu menu;
   private final @Nullable String titleKey;
   private final String gameTitleKey;
   private final Menus menus = Menus.get();
   private String heading = "";
   private @Nullable Language language;
   private @Nullable IMEPreeditOverlay composition;
   private boolean typing;
   private double seconds = -1.0;

   protected Page(String title, String gameTitle, @Nullable Screen parent) {
      super(Component.translatable(gameTitle));
      this.titleKey = title;
      this.gameTitleKey = gameTitle;
      this.parent = parent;
      this.menu = new Menu(this.menus.session(), this.menus.font());
   }

   protected Page(Component title, @Nullable Screen parent) {
      super(title);
      this.titleKey = null;
      this.gameTitleKey = "";
      this.parent = parent;
      this.menu = new Menu(this.menus.session(), this.menus.font());
   }

   @Override
   public Component getTitle() {
      return this.titleKey == null ? super.getTitle() : Component.literal(Words.of(this.titleKey, this.gameTitleKey));
   }

   public static @Nullable Page in(@Nullable Screen screen) {
      return screen instanceof Page page ? page : (screen instanceof Wrapped wrapped ? wrapped.page() : null);
   }

   public final Menu menu() {
      return this.menu;
   }

   protected abstract Arrangement content();

   protected List<MenuItem> footer() {
      return List.of(new MenuItem("done", CommonComponents.GUI_DONE.getString(), this::goBack));
   }

   protected abstract Screen vanilla();

   protected boolean hasLogo() {
      return false;
   }

   protected String heading() {
      return Words.large(this.getTitle().getString());
   }

   /** Whether settings of this page can have a picture of before and after, see UraniumLook. */
   protected boolean hasPreviews() {
      return false;
   }

   protected void beforeFrame(double seconds) {
   }

   protected void drawOver(GuiGraphicsExtractor graphics) {
   }

   protected boolean isBeforeWorld() {
      return true;
   }

   protected void escape(KeyEvent event) {
      if (this.shouldCloseOnEsc()) {
         this.goBack();
      }
   }

   protected boolean otherKey(KeyEvent event) {
      return false;
   }

   protected boolean move(int direction) {
      return false;
   }

   protected void keyChosen(KeyBind bind, Key key) {
   }

   protected final void rebuild() {
      this.language = Language.getInstance();
      this.menu.show(this.content(), this.footer());
   }

   protected final boolean fits(String title) {
      return this.menus.titleWidth(title) <= this.width - 24;
   }

   protected final boolean comesFromGame() {
      return this.isBeforeWorld() && Backdrop.isStarting();
   }

   protected final void open(Screen screen) {
      this.menu.play(Sound.OPEN);
      this.minecraft.gui.setScreen(Swap.fitting(screen));
   }

   protected final void goBack() {
      this.menu.play(Sound.BACK);
      this.onClose();
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(Swap.fitting(this.parent));
   }

   protected final boolean friendsKey(KeyEvent event) {
      if (this.minecraft.options.keyFriends.matches(event) && !this.minecraft.isOfflineDeveloperMode()) {
         OnlineOptionsScreen.confirmFriendsListEnabled(this.minecraft, () -> this.minecraft.gui.setScreen(new FriendsOverlayScreen(this.minecraft, this)), this);
         return true;
      } else {
         return false;
      }
   }

   private void safely(Runnable action) {
      try {
         action.run();
      } catch (RuntimeException | LinkageError e) {
         Fallback.leave(this, e);
      }
   }

   @Override
   public void added() {
      this.safely(() -> {
         this.menus.step();
         this.rebuild();
         this.menu.open(this.comesFromGame() ? 0.16 : 0.0);
      });
   }

   @Override
   public void removed() {
      UraniumLook.away(this.menu);
      this.menu.stopListening();
      this.menu.stopEditing();
      this.typing = false;
   }

   @Override
   protected void init() {
      this.repositionElements();
   }

   @Override
   protected void repositionElements() {
      this.safely(() -> {
         if (this.language != null && this.language != Language.getInstance()) {
            this.rebuild();
         }

         this.heading = this.heading();
         this.menu.resize(new Frame(this.width, this.height));
      });
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics) {
      this.seconds = this.step();
      if (this.minecraft.level != null) {
         if (this.isBeforeWorld()) {
            Backdrop.paint(graphics, this.seconds);
         } else {
            graphics.fill(0, 0, this.width, this.height, -16777216);
         }
      }

      this.minecraft.gui.hud.extractDeferredSubtitles();
   }

   private double step() {
      double seconds = this.menus.step();
      return this.minecraft.gui.overlay() != null && !StartupScreen.isRevealingMainMenu() ? 0.0 : seconds;
   }

   @Override
   public final void extractRenderState(GuiGraphicsExtractor graphics) {
      try {
         double seconds = this.seconds < 0.0 ? this.step() : this.seconds;
         this.seconds = -1.0;
         this.beforeFrame(seconds);
         this.menu.advance(seconds);
         if (this.hasPreviews()) {
            UraniumLook.before(this.menus.font(), this.menu, seconds);
         }

         this.menus.paint(graphics, this.menu, this.hasLogo() ? null : this.heading);
         UraniumLook.pictures(graphics, this.menu);
         this.pointer(graphics);
         this.composition(graphics);
         this.drawOver(graphics);
      } catch (RuntimeException | LinkageError e) {
         Fallback.leave(this, e);
      }
   }

   private void pointer(GuiGraphicsExtractor graphics) {
      FigureView figure = this.menu.figure();
      if (this.menu.isOverWidget(graphics.mouseX(), graphics.mouseY())) {
         graphics.requestCursor(CursorTypes.POINTING_HAND);
      } else if (figure != null && figure.contains(graphics.mouseX(), graphics.mouseY())) {
         graphics.requestCursor(CursorTypes.RESIZE_EW);
      }
   }

   private void composition(GuiGraphicsExtractor graphics) {
      TextField field = this.menu.editing();
      if (this.typing != (field != null)) {
         this.typing = field != null;
         this.composition = null;
         this.minecraft.textInputManager().onTextInputFocusChange(this, this.typing);
      }

      if (field != null) {
         if (this.composition != null) {
            this.composition.updateInputPosition(field.right(), field.y());
            graphics.setPreeditOverlay(this.composition);
         } else {
            this.minecraft.textInputManager().setTextInputArea(field.right(), field.y(), field.right() + 1, field.y() + 9);
         }
      }
   }

   @Override
   public final boolean isInputCaptured() {
      return this.menu.editing() != null || this.menu.listening() != null;
   }

   @Override
   public final boolean keyPressed(KeyEvent event) {
      boolean[] used = new boolean[]{true};
      this.safely(() -> used[0] = this.key(event));
      return used[0];
   }

   private boolean key(KeyEvent event) {
      KeyBind listening = this.menu.listening();
      if (listening != null) {
         if (event.repeat()) {
            return true;
         }

         this.menu.stopListening();
         this.keyChosen(listening, InputConstants.getKey(event));
         return true;
      } else {
         if (event.isUp() || event.isDown()) {
            int direction = event.isUp() ? -1 : 1;
            if (!event.hasShiftDown() || !this.move(direction)) {
               this.menu.arrow(0, direction);
            }
         } else if (event.isCycleFocus()) {
            this.menu.tab(event.hasShiftDown());
         } else if (this.menu.editing() != null) {
            this.typingKey(event);
         } else if (event.isLeft() || event.isRight()) {
            this.menu.arrow(event.isLeft() ? -1 : 1, 0);
         } else if (event.isSelection()) {
            if (!event.repeat()) {
               this.menu.useFocused();
            }
         } else {
            if (!event.isEscape()) {
               return this.otherKey(event);
            }

            if (!event.repeat()) {
               this.escape(event);
            }
         }

         return true;
      }
   }

   private void typingKey(KeyEvent event) {
      TextField field = this.menu.editing();
      if (event.isConfirmation()) {
         this.menu.confirmEditing();
      } else if (event.isEscape()) {
         this.menu.finishEditing();
      } else if (event.isLeft() || event.isRight()) {
         field.moveCursor(event.isLeft() ? -1 : 1);
         this.menu.refresh();
      } else if (event.input() == InputConstants.KEY_HOME || event.input() == InputConstants.KEY_END) {
         field.moveCursor(event.input() == InputConstants.KEY_HOME ? -field.text().length() : field.text().length());
         this.menu.refresh();
      } else if (event.input() == 76 && field.moveCursor(1)) {
         this.menu.erase(false);
      } else if (event.input() == 42 || event.input() == 76) {
         this.menu.erase(event.hasControlDownWithQuirk());
      } else if (event.isPaste()) {
         this.menu.type(this.minecraft.keyboardHandler.getClipboard());
      } else if (event.isCopy() && !field.isEmpty()) {
         this.minecraft.keyboardHandler.setClipboard(field.text());
      }
   }

   @Override
   public final boolean keyReleased(KeyEvent event) {
      this.safely(this.menu::refresh);
      return false;
   }

   @Override
   public final boolean charTyped(CharacterEvent event) {
      this.safely(() -> this.menu.type(event.codepointAsString()));
      return true;
   }

   @Override
   public final boolean preeditUpdated(@Nullable PreeditEvent event) {
      this.composition = event == null ? null : new IMEPreeditOverlay(event, this.font, 10);
      return true;
   }

   @Override
   public final void update(DeltaTracker deltaTracker) {
      super.update(deltaTracker);
      if (this.menu.isSliding()) {
         Window window = this.minecraft.getWindow();
         this.safely(() -> this.menu.drag(this.minecraft.mouseHandler.getScaledXPos(window), this.minecraft.mouseHandler.getScaledYPos(window)));
      }
   }

   @Override
   public final void mouseMoved(double x, double y) {
      this.safely(() -> this.menu.pointAt(x, y));
   }

   @Override
   public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      this.safely(() -> {
         KeyBind listening = this.menu.listening();
         if (listening != null) {
            this.menu.stopListening();
            this.keyChosen(listening, Type.MOUSE.getOrCreate(event.button()));
         } else if (event.isLeftMouse()) {
            this.menu.press(event.x(), event.y());
         } else if (event.isRightMouse()) {
            this.menu.clickBackwards(event.x(), event.y());
         }
      });
      return true;
   }

   @Override
   public final boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (event.isLeftMouse()) {
         this.safely(() -> this.menu.drag(event.x(), event.y()));
      }

      return true;
   }

   @Override
   public final boolean mouseReleased(MouseButtonEvent event) {
      if (event.isLeftMouse()) {
         this.safely(this.menu::release);
      }

      return true;
   }

   @Override
   public final boolean mouseScrolled(double x, double y, double sideways, double notches) {
      this.safely(() -> this.menu.wheel(notches));
      return true;
   }

   @Override
   public final void updateNarratedWidget(NarrationElementOutput output) {
      Narration.describe(this.menu, output);
   }
}
