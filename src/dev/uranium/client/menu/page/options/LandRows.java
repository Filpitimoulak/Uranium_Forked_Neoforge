package dev.uranium.client.menu.page.options;

import dev.uranium.client.menu.page.Make;
import dev.uranium.client.menu.page.Words;
import dev.uranium.client.menu.state.Menu;
import dev.uranium.client.menu.widget.Cycle;
import dev.uranium.client.menu.widget.Slider;
import dev.uranium.client.menu.widget.Widget;

/** Rows of Uranium's pages about distant land. */
final class LandRows {
   private LandRows() {
   }

   static Widget slider(String key, int steps, Slider.Setting setting) {
      return Make.withTip(new Slider(key, Words.of(key, key), steps - 1, setting), key);
   }

   /** The player's own mix, if there is one, stands behind the last step, as in Minecraft's own Graphics. */
   static Widget slider(Joined joined, Menu menu) {
      return new Slider(joined.key(), Words.ours(joined.key()), () -> last(joined), new Slider.Setting() {
         @Override
         public double fraction() {
            int now = joined.current();
            return now == Joined.CUSTOM ? 1.0 : (double)now / last(joined);
         }

         @Override
         public void set(double fraction) {
            int place = (int)Math.round(fraction * last(joined));
            say(joined, joined.choose(place == joined.count() ? Joined.CUSTOM : place), menu);
         }

         @Override
         public String text() {
            return joined.name(joined.current());
         }
      }).withTip(joined::tip);
   }

   /** A notice takes the place of the description, so it brings along what the step does. */
   private static void say(Joined joined, String notice, Menu menu) {
      menu.notice(notice.isEmpty() ? "" : joined.withStep(notice));
   }

   private static int last(Joined joined) {
      return joined.hasMix() ? joined.count() : joined.count() - 1;
   }

   static Widget cycle(Joined joined, Menu menu) {
      return new Cycle(joined.key(), Words.ours(joined.key()), new Cycle.Setting() {
         @Override
         public String text() {
            return joined.name(joined.current());
         }

         @Override
         public boolean isOff() {
            return this.text().equals(Make.off());
         }

         @Override
         public void step(int direction) {
            say(joined, joined.step(direction), menu);
         }
      }).withTip(joined::tip);
   }
}
