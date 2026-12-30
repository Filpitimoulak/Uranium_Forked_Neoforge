package dev.uranium.client.menu.page;

import dev.uranium.client.menu.state.Menu;
import dev.uranium.client.menu.widget.Choice;
import dev.uranium.client.menu.widget.ListEntry;
import dev.uranium.client.menu.widget.PackEntry;
import dev.uranium.client.menu.widget.Slider;
import dev.uranium.client.menu.widget.Toggle;
import dev.uranium.client.menu.widget.WardrobeEntry;
import dev.uranium.client.menu.widget.Widget;
import java.util.List;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.network.chat.Component;

final class Narration {
   private Narration() {
   }

   static void describe(Menu menu, NarrationElementOutput output) {
      Widget focused = menu.focused();
      if (focused != null) {
         List<Widget> all = menu.widgets().stream().filter(Widget::canFocus).toList();
         if (all.size() > 1) {
            output.add(NarratedElementType.POSITION, Component.translatable("narrator.position.screen", all.indexOf(focused) + 1, all.size()));
         }

         NarrationElementOutput inner = output.nest();
         inner.add(NarratedElementType.TITLE, name(focused));
         String tip = menu.tip();
         if (!tip.isEmpty()) {
            inner.add(NarratedElementType.HINT, tip.endsWith(".") ? tip.substring(0, tip.length() - 1) : tip);
         }

         inner.add(NarratedElementType.USAGE, usage(focused, output.narrationTrigger() == NarrationTrigger.MOUSE));
      }
   }

   private static Component name(Widget widget) {
      String text = widget.value().isEmpty() ? widget.label() : widget.label() + ", " + widget.value();

      boolean chosen = switch (widget) {
         case Choice choice -> choice.isChosen();
         case ListEntry entry -> entry.isChosen();
         case PackEntry pack -> pack.isActive();
         case WardrobeEntry entry -> entry.isWorn();
         default -> false;
      };
      return chosen ? Component.translatable("narrator.select", text) : Component.literal(text);
   }

   private static Component usage(Widget widget, boolean mouse) {
      return Component.translatable(switch (widget) {
         case Slider slider -> mouse ? "narration.slider.usage.hovered" : "narration.slider.usage.focused";
         case Toggle toggle when toggle.isOn() -> mouse ? "narration.checkbox.usage.hovered.uncheck" : "narration.checkbox.usage.focused.uncheck";
         case Toggle toggle -> mouse ? "narration.checkbox.usage.hovered.check" : "narration.checkbox.usage.focused.check";
         default -> mouse ? "narration.button.usage.hovered" : "narration.button.usage.focused";
      });
   }
}
