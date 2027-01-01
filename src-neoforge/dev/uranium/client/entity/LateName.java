package dev.uranium.client.entity;

import net.minecraft.network.chat.Component;

/** Stands for a mob's name that nobody has asked for yet, see entities.asked_names. Known by being this very object, never by what it says. */
public final class LateName {
   public static final Component NOT_YET = Component.empty();

   private LateName() {
   }
}
