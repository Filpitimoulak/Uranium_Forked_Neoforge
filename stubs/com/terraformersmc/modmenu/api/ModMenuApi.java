package com.terraformersmc.modmenu.api;

/** Only for compiling, never in the jar: the part of Mod Menu's documented interface that Uranium uses. Written by hand from its documentation. */
public interface ModMenuApi {
   default ConfigScreenFactory<?> getModConfigScreenFactory() {
      return screen -> null;
   }
}
