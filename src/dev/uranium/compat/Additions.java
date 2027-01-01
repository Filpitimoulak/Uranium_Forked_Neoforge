package dev.uranium.compat;

import java.lang.reflect.Method;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

public final class Additions {
   private Additions() {
   }

   /** Whether a mixin of another mod has changed this class. */
   public static boolean byOthers(Class<?> type) {
      try {
         for (Method method : type.getDeclaredMethods()) {
            MixinMerged mark = method.getAnnotation(MixinMerged.class);
            if (mark != null && !mark.mixin().startsWith("dev.uranium.")) {
               return true;
            }
         }

         return false;
      } catch (LinkageError e) {
         return true;
      }
   }
}
