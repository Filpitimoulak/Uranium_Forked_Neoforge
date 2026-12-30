package dev.uranium.client.timer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import org.jspecify.annotations.Nullable;

/** A label inside other labels, and the pass it belongs to. Every path is worked out once and then remembered. */
final class Step {
   private static final int MOST = 256;
   final @Nullable Step above;
   final int pass;
   final String name;
   final boolean onePiece;
   private final PassNames names;
   private final BiFunction<String, String, @Nullable String> rule;
   private final Map<String, Step> below = new HashMap<>();

   Step(@Nullable Step above, String name, PassNames names, BiFunction<String, String, @Nullable String> rule) {
      this.above = above;
      this.name = name;
      this.names = names;
      this.rule = rule;
      this.pass = names.number(name);
      this.onePiece = PassNames.isOnePiece(name);
   }

   Step below(String label) {
      Step step = this.below.get(label);
      if (step == null) {
         String name = this.rule.apply(this.name, label);
         step = new Step(this, name == null ? this.name : name, this.names, this.rule);
         if (this.below.size() < MOST) {
            this.below.put(label, step);
         }
      }

      return step;
   }
}
