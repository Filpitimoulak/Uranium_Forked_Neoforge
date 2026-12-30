package dev.uranium.distant;

import dev.uranium.mixin.UraniumMixinPlugin;

/** Whether the top of a coarse column shows the mean color of the ground around its middle instead of the one block that lies there. */
public final class CalmColors {
   public static final String NAME = "distant.calm_colors";
   /** What players get who never chose. */
   public static final boolean USUALLY_ON = true;
   private static volatile boolean on = UraniumMixinPlugin.states().choices().get(NAME, USUALLY_ON);

   private CalmColors() {
   }

   public static boolean isOn() {
      return on;
   }

   /** Only for land that is made from now on. */
   public static void use(boolean on) {
      CalmColors.on = on;
   }
}
