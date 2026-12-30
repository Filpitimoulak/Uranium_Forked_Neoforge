package dev.uranium.client.developer;

import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.PlainPage;
import dev.uranium.client.menu.page.Swap;
import dev.uranium.client.menu.page.developer.DeveloperPage;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

public final class DeveloperKeys {
   private static final int U = 117;
   private static int scene = -1;

   private DeveloperKeys() {
   }

   public static void press(KeyEvent event) {
      if (event.hasControlDown() && event.hasAltDown() && !event.repeat()) {
         Minecraft minecraft = Minecraft.getInstance();
         Screen screen = minecraft.gui.screen();
         if (minecraft.gui.overlay() == null && !(screen instanceof LevelLoadingScreen)) {
            if (event.shortcutKey() == 117) {
               if (Page.in(screen) instanceof DeveloperPage || PlainPage.shows(screen, DeveloperPage.class)) {
                  screen.onClose();
               } else {
                  Director.stop();
                  minecraft.gui.setScreen(Swap.fitting(new DeveloperPage(screen)));
               }
            } else {
               int direction = event.key() == 79 ? 1 : (event.key() == 80 ? -1 : 0);
               if (direction != 0 && screen == null && TestWorld.isOpen()) {
                  List<TestScene> all = TestScene.all();
                  visit(all.get(Math.floorMod(scene < 0 && direction < 0 ? -1 : scene + direction, all.size())));
               }
            }
         }
      }
   }

   public static void visit(TestScene wanted) {
      scene = TestScene.all().indexOf(wanted);
      Act.visit(wanted);
   }
}
