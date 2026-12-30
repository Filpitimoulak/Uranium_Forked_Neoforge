package dev.uranium.compat;

import java.lang.reflect.Method;
import java.util.Set;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

public final class Additions {
   private Additions() {
   }

   public static boolean byOthers(Class<?> type) {
      return byOthers(type, Set.of());
   }

   /** The mixins in known were looked at and don't count. */
   public static boolean byOthers(Class<?> type, Set<String> known) {
      try {
         for (Method method : type.getDeclaredMethods()) {
            MixinMerged mark = method.getAnnotation(MixinMerged.class);
            if (mark != null && !mark.mixin().startsWith("dev.uranium.") && !known.contains(mark.mixin())) {
               return true;
            }
         }

         return false;
      } catch (LinkageError e) {
         return true;
      }
   }
}
