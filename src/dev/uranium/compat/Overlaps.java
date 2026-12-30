package dev.uranium.compat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

public final class Overlaps {
   private static final String[] PACKAGES = new String[]{"dev.uranium.mixin.", "dev.uranium.client.mixin."};
   /**
    * These take nothing over. The report key leaves chat, scoreboard and titles out of the one frame of its picture, as F1 does for as long as one likes.
    * What other mods do there goes on in every other frame. If they replace what it needs itself, it is still switched off.
    */
   private static final Set<String> LEAVES_THE_REST = Set.of("view.report_key");
   private final Map<String, List<MixinReader.Place>> replaced = new LinkedHashMap<>();
   private final Map<String, List<MixinReader.Place>> hooks = new LinkedHashMap<>();
   private final Map<String, List<MixinReader.Redirected>> redirected = new LinkedHashMap<>();
   /** Calls that a wrap of ours doesn't always make. What another mod does with such a call would be left out, or ours, depending on whose wrap is the outer one. */
   private final Map<String, List<MixinReader.Redirected>> passedOver = new LinkedHashMap<>();
   private final Set<String> classes = new HashSet<>();
   private final boolean isClient;

   public Overlaps(List<Path> own, boolean isClient) throws IOException {
      this.isClient = isClient;
      MixinReader.read(own, isClient, target -> true, mixin -> {
         String module = moduleOf(mixin.name());
         if (module != null) {
            List<MixinReader.Place> replaced = this.replaced.computeIfAbsent(module, id -> new ArrayList<>());
            if (!LEAVES_THE_REST.contains(module)) {
               replaced.addAll(mixin.replaced());
               this.passedOver.computeIfAbsent(module, id -> new ArrayList<>()).addAll(mixin.passedOver());
            }

            this.hooks.computeIfAbsent(module, id -> new ArrayList<>()).addAll(mixin.touched());
            this.redirected.computeIfAbsent(module, id -> new ArrayList<>()).addAll(mixin.redirected());
            mixin.replaced().forEach(place -> this.classes.add(place.owner()));
            mixin.touched().forEach(place -> this.classes.add(place.owner()));
         }
      });
   }

   public static String moduleOf(String mixin) {
      for (String start : PACKAGES) {
         if (mixin.startsWith(start)) {
            String path = mixin.substring(start.length(), Math.max(start.length(), mixin.lastIndexOf(46)));
            // The timers and turns are no parts, only tools. They have switches of their own.
            return !path.equals("core") && !path.startsWith("core.") && !path.equals("timers") && !path.equals("turns") ? path : null;
         }
      }

      throw new IllegalArgumentException(mixin + " is not one of ours");
   }

   private static boolean isFine(String module, String mod, List<Path> roots, MixinReader.Mixin mixin) {
      for (Checked checked : Checked.ALL) {
         if (checked.covers(module, mod, mixin.name())) {
            return checked.needs() == null || MixinReader.hasMethod(roots, checked.needs());
         }
      }

      return false;
   }

   public List<MixinReader.Place> replacedBy(String module) {
      return this.replaced.getOrDefault(module, List.of());
   }

   public List<MixinReader.Redirected> passedOverBy(String module) {
      return this.passedOver.getOrDefault(module, List.of());
   }

   public List<String> neighbours(List<Path> roots) throws IOException {
      List<String> result = new ArrayList<>();
      MixinReader.read(roots, this.isClient, this.classes::contains, mixin -> this.hooks.forEach((module, hooks) -> {
         for (MixinReader.Place touched : mixin.touched()) {
            if (hooks.stream().anyMatch(touched::meets)) {
               result.add(module + "\t" + touched + (touched.inMiddle() ? "" : " (edge)") + "\t" + mixin.name());
            }
         }
      }));
      return result;
   }

   public Map<String, List<Overlaps.Overlap>> with(String mod, List<Path> roots) throws IOException {
      Map<String, List<Overlaps.Overlap>> result = new LinkedHashMap<>();
      MixinReader.read(roots, this.isClient, this.classes::contains, mixin -> this.compare(mod, roots, mixin, result));
      return result;
   }

   private void compare(String mod, List<Path> roots, MixinReader.Mixin mixin, Map<String, List<Overlaps.Overlap>> result) {
      for (Entry<String, List<MixinReader.Place>> entry : this.replaced.entrySet()) {
         String module = entry.getKey();
         List<MixinReader.Place> found = new ArrayList<>();

         for (MixinReader.Place touched : mixin.touched()) {
            entry.getValue().stream().filter(own -> own.swallows(touched)).findFirst().ifPresent(found::add);
         }

         for (MixinReader.Place rewritten : mixin.rewritten()) {
            this.hooks.get(module).stream().filter(hook -> hook.inMiddle() && hook.meets(rewritten)).findFirst().ifPresent(found::add);
         }

         for (MixinReader.Redirected call : mixin.redirected()) {
            this.redirected.get(module).stream().filter(own -> own.meets(call)).findFirst().ifPresent(own -> found.add(own.place()));
         }

         for (MixinReader.Redirected call : mixin.wrapped()) {
            this.passedOver.getOrDefault(module, List.of()).stream().filter(own -> own.meets(call)).findFirst().ifPresent(own -> found.add(own.place()));
         }

         if (!found.isEmpty() && !isFine(module, mod, roots, mixin)) {
            found.stream()
               .distinct()
               .forEach(place -> result.computeIfAbsent(module, id -> new ArrayList<>()).add(new Overlaps.Overlap(mod, mixin.name(), place)));
         }
      }
   }

   public record Overlap(String mod, String mixin, MixinReader.Place place) {
   }
}
