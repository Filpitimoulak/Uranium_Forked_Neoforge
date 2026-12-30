package dev.uranium.client.distant;

/** Which rule holds in this world when distant land gives way to the game's own server, and what it says. The two were measured apart, so they never mix. */
final class GivingWay {
   enum Rule {
      /** distant.server_first is off. */
      NONE,
      /** ServerFirst: in a fast flight. */
      TRAVELLING,
      /** LateServer: a world with fixed trees, whatever the switch says. */
      FIXED_TREES;

      static Rule here(boolean isChosen, boolean hasFixedTrees) {
         return hasFixedTrees ? FIXED_TREES : isChosen ? TRAVELLING : NONE;
      }
   }

   private final ServerFirst travelling = new ServerFirst();
   private final LateServer fixedTrees = new LateServer();

   /** For now, behind, travels and isShort see ServerFirst. */
   boolean givesWay(Rule rule, long now, long behind, boolean travels, boolean isShort) {
      return switch (rule) {
         case NONE -> false;
         case TRAVELLING -> this.travelling.givesWay(now, behind, travels, isShort);
         case FIXED_TREES -> this.fixedTrees.givesWay(behind);
      };
   }

   static int threads(Rule rule, int wanted, boolean givesWay, int processors) {
      return switch (rule) {
         case NONE -> wanted;
         case TRAVELLING -> ServerFirst.threads(wanted, givesWay, processors);
         case FIXED_TREES -> LateServer.threads(wanted, givesWay);
      };
   }
}
