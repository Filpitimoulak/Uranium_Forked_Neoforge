package dev.uranium.client.menu.page.options;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.client.gui.components.AbstractCycleButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * A setting in front of several others, with Minecraft's own button or slider. "Custom" is a place of its own only for a player who has a mix of their own, and
 * leads back to it; it stands last, as on Minecraft's Graphics slider. chosen: hears after each choice what the player should know, or nothing.
 */
final class JoinedControl {
   private JoinedControl() {
   }

   /** The steps that can be reached now, in their order. */
   private static List<Integer> places(Joined setting) {
      List<Integer> places = new ArrayList<>(IntStream.range(0, setting.count()).boxed().toList());
      if (setting.hasMix()) {
         places.add(Joined.CUSTOM);
      }

      return places;
   }

   /** Minecraft's button that goes around its values, with Shift and the mouse wheel too. */
   static final class Cycle {
      private final Joined setting;
      private final CycleButton<Integer> button;

      Cycle(Joined setting, Consumer<String> chosen) {
         this.setting = setting;
         this.button = CycleButton.<Integer>builder(step -> Component.literal(setting.name(step)), setting::current)
            .withValues(new AbstractCycleButton.ValueListSupplier<Integer>() {
               @Override
               public List<Integer> getSelectedList() {
                  return places(setting);
               }

               @Override
               public List<Integer> getDefaultList() {
                  return places(setting);
               }
            })
            .withTooltip(step -> Tooltip.create(Component.literal(setting.tip())))
            .create(Component.translatable(setting.key()), (pressed, step) -> chosen.accept(setting.choose(step)));
      }

      AbstractWidget widget() {
         return this.button;
      }

      void show() {
         this.button.setValue(this.setting.current());
      }
   }

   /** Minecraft's slider with one place for each step. The arrow keys go from step to step instead of from pixel to pixel. */
   static final class Handle extends AbstractSliderButton {
      private final Joined setting;
      private final Consumer<String> chosen;

      Handle(Joined setting, Consumer<String> chosen) {
         super(0, 0, 150, 20, Component.empty(), 0.0);
         this.setting = setting;
         this.chosen = chosen;
         this.show();
      }

      void show() {
         List<Integer> places = places(this.setting);
         this.value = (double)places.indexOf(this.setting.current()) / (places.size() - 1);
         this.updateMessage();
      }

      @Override
      protected void updateMessage() {
         this.setMessage(CommonComponents.optionNameValue(Component.translatable(this.setting.key()), Component.literal(this.setting.name(this.setting.current()))));
      }

      @Override
      protected void applyValue() {
         List<Integer> places = places(this.setting);
         int step = places.get((int)Math.round(this.value * (places.size() - 1)));
         if (step != this.setting.current()) {
            this.chosen.accept(this.setting.choose(step));
         }
      }

      @Override
      public boolean keyPressed(KeyEvent event) {
         if (!this.canChangeValue || !event.isLeft() && !event.isRight()) {
            return super.keyPressed(event);
         }

         this.setValue(this.value + (event.isLeft() ? -1.0 : 1.0) / (places(this.setting).size() - 1));
         return true;
      }

      /** Between two steps the handle goes to the nearer one. */
      @Override
      public void onRelease(MouseButtonEvent event) {
         super.onRelease(event);
         this.show();
      }
   }
}
