package dev.uranium.module;

import java.io.IOException;
import org.jspecify.annotations.Nullable;

public interface Surroundings {
   boolean isInstalled(String var1);

   @Nullable String overlappingMod(String var1);

   boolean hasFailed(String var1);

   default void tryAgain(String module) throws IOException {
   }
}
