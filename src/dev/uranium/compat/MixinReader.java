package dev.uranium.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

public final class MixinReader {
   private static final String INJECTORS = "Lorg/spongepowered/asm/mixin/injection/";
   private static final String MORE_INJECTORS = "Lcom/llamalad7/mixinextras/injector/";
   private static final String OPERATION = "com/llamalad7/mixinextras/injector/wrapoperation/Operation";
   private static final String OWN = "dev/uranium/";
   /** What takes the place of the call, so that a wrap around it that doesn't call the original leaves it out. All others still run: conditions, and what changes that which goes in or comes out. */
   private static final Set<String> ON_THE_CALL = Set.of("Redirect", "WrapOperation");
   private static final Set<String> EDGES = Set.of("HEAD", "RETURN", "TAIL");
   private static final Pattern LAMBDA = Pattern.compile("lambda\\\\?\\$(\\w+)\\\\?\\$");

   private static final Pattern MIXIN_CONFIG = Pattern.compile("\\[\\[\\s*mixins\\s*]]\\s*config\\s*=\\s*\"([^\"]+)\"");

   private MixinReader() {
   }

   public static void read(List<Path> roots, boolean isClient, Predicate<String> targets, Consumer<MixinReader.Mixin> output) throws IOException {
      Path description = find(roots, "fabric.mod.json");
      if (description != null) {
         JsonElement configs = json(description).get("mixins");
         if (configs != null && configs.isJsonArray()) {
            for (JsonElement entry : configs.getAsJsonArray()) {
               String config = entry.isJsonObject() ? entry.getAsJsonObject().get("config").getAsString() : entry.getAsString();
               String environment = entry.isJsonObject() && entry.getAsJsonObject().has("environment")
                  ? entry.getAsJsonObject().get("environment").getAsString()
                  : "*";
               if (environment.equals("*") || environment.equals(isClient ? "client" : "server")) {
                  readConfig(roots, find(roots, config), isClient, targets, output);
               }
            }
         }
      } else {
         // NeoForge: the lists stand in META-INF/neoforge.mods.toml, as [[mixins]] with config = "...". Each list's own "client" part says what is only for the client.
         Path toml = find(roots, "META-INF/neoforge.mods.toml");
         if (toml != null) {
            Matcher entry = MIXIN_CONFIG.matcher(Files.readString(toml, StandardCharsets.UTF_8));
            while (entry.find()) {
               readConfig(roots, find(roots, entry.group(1)), isClient, targets, output);
            }
         }
      }
   }

   static boolean hasMethod(List<Path> roots, String method) {
      int bracket = method.indexOf(40);
      int dot = method.lastIndexOf(46, bracket);
      Path file = find(roots, method.substring(0, dot).replace('.', '/') + ".class");
      if (file == null) {
         return false;
      }

      ClassNode node = new ClassNode(589824);

      try (InputStream in = Files.newInputStream(file)) {
         new ClassReader(in.readAllBytes()).accept(node, 7);
      } catch (IOException e) {
         return false;
      }

      return node.methods.stream().anyMatch(found -> found.name.equals(method.substring(dot + 1, bracket)) && found.desc.equals(method.substring(bracket)));
   }

   private static @Nullable Path find(List<Path> roots, String name) {
      for (Path root : roots) {
         Path file = root.resolve(name);
         if (Files.exists(file)) {
            return file;
         }
      }

      return null;
   }

   private static JsonObject json(Path file) throws IOException {
      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         return JsonParser.parseReader(reader).getAsJsonObject();
      } catch (RuntimeException e) {
         throw new IOException("Cannot read " + file, e);
      }
   }

   private static void readConfig(List<Path> roots, @Nullable Path file, boolean isClient, Predicate<String> targets, Consumer<MixinReader.Mixin> output) throws IOException {
      if (file != null) {
         JsonObject config = json(file);
         if (config.has("package")) {
            String folder = config.get("package").getAsString().replace('.', '/') + "/";

            for (String list : new String[]{"mixins", isClient ? "client" : "server"}) {
               for (JsonElement name : config.has(list) ? config.getAsJsonArray(list) : new JsonArray()) {
                  Path mixinFile = find(roots, folder + name.getAsString().replace('.', '/') + ".class");
                  if (mixinFile != null) {
                     try (InputStream in = Files.newInputStream(mixinFile)) {
                        MixinReader.Mixin mixin = readClass(in.readAllBytes(), targets);
                        if (mixin != null) {
                           output.accept(mixin);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   static MixinReader.@Nullable Mixin readClass(byte[] bytes, Predicate<String> isWanted) {
      ClassNode node = new ClassNode(589824);
      ClassReader reader = new ClassReader(bytes);
      // Only of our own mixins the code is looked at, to know which wraps don't always call the original.
      reader.accept(node, reader.getClassName().startsWith(OWN) ? ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES : 7);
      AnnotationNode mixin = annotation(node.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
      if (mixin == null) {
         return null;
      }

      List<String> targets = new ArrayList<>();

      for (Object target : list(value(mixin, "value"))) {
         targets.add(((Type)target).getClassName());
      }

      for (Object target : list(value(mixin, "targets"))) {
         targets.add(((String)target).replace('/', '.'));
      }

      targets.removeIf(target -> !isWanted.test(target));
      if (targets.isEmpty()) {
         return null;
      }

      MixinReader.Mixin result = new MixinReader.Mixin(node.name.replace('/', '.'));
      AnnotationNode standsIn = annotation(node.invisibleAnnotations, Type.getDescriptor(StandsInFor.class));
      if (standsIn != null) {
         for (String kind : new String[]{"value", "middleOf"}) {
            for (Object name : list(value(standsIn, kind))) {
               String full = (String)name;
               int dot = full.lastIndexOf(46);
               result.replaced.add(new MixinReader.Place(full.substring(0, dot), full.substring(dot + 1), null, kind.equals("middleOf")));
            }
         }
      }

      for (MethodNode method : node.methods) {
         readMethod(method, targets, result, node.name.startsWith(OWN) && annotation(method.invisibleAnnotations, Type.getDescriptor(PassesOn.class)) == null);
      }

      return result;
   }

   private static void readMethod(MethodNode method, List<String> targets, MixinReader.Mixin output, boolean mayStandIn) {
      List<AnnotationNode> annotations = new ArrayList<>();
      if (method.visibleAnnotations != null) {
         annotations.addAll(method.visibleAnnotations);
      }

      if (method.invisibleAnnotations != null) {
         annotations.addAll(method.invisibleAnnotations);
      }

      boolean isPlain = !method.name.startsWith("<") && (method.access & 5120) == 0;

      for (AnnotationNode annotation : annotations) {
         String kind = annotation.desc.substring(annotation.desc.lastIndexOf(47) + 1, annotation.desc.length() - 1);
         if (annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") || annotation.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) {
            isPlain = false;
            boolean skips = mayStandIn && (kind.equals("WrapWithCondition") || kind.startsWith("Wrap") && maySkipOriginal(method));
            boolean takesOver = kind.equals("Inject") && Boolean.TRUE.equals(value(annotation, "cancellable")) || kind.equals("WrapMethod") && skips;

            for (Object selector : list(value(annotation, "method"))) {
               for (MixinReader.Place place : places((String)selector, targets, !isAtEdge(kind, annotation))) {
                  output.touched.add(place);
                  if (kind.equals("Redirect")) {
                     list(value(annotation, "at")).forEach(point -> output.redirected.add(new MixinReader.Redirected(place, called((AnnotationNode)point))));
                  }

                  if (ON_THE_CALL.contains(kind) || skips && !kind.equals("WrapMethod")) {
                     for (Object point : list(value(annotation, "at"))) {
                        MixinReader.Redirected call = new MixinReader.Redirected(place, called((AnnotationNode)point));
                        (skips ? output.passedOver : output.wrapped).add(call);
                     }
                  }

                  if (takesOver) {
                     output.replaced.add(new MixinReader.Place(place.owner, place.name, place.descriptor, false));
                  }
               }
            }
         } else if (kind.equals("Overwrite")) {
            for (String target : targets) {
               output.replaced.add(new MixinReader.Place(target, method.name, method.desc, false));
            }
         } else if (kind.equals("Shadow") || kind.equals("Unique") || kind.equals("Accessor") || kind.equals("Invoker")) {
            isPlain = false;
         }
      }

      if (isPlain) {
         for (String target : targets) {
            MixinReader.Place place = new MixinReader.Place(target, method.name, method.desc, true);
            output.touched.add(place);
            output.rewritten.add(place);
         }
      }
   }

   /** Whether there is a way through this method that doesn't call the original. A lambda that calls it doesn't count, nobody knows here whether it is run. */
   private static boolean maySkipOriginal(MethodNode method) {
      InsnList code = method.instructions;
      BitSet seen = new BitSet(code.size());
      ArrayDeque<AbstractInsnNode> open = new ArrayDeque<>();
      open.add(code.getFirst());

      while (!open.isEmpty()) {
         AbstractInsnNode at = open.pop();
         if (at == null || seen.get(code.indexOf(at))) {
            continue;
         }

         seen.set(code.indexOf(at));
         if (at instanceof MethodInsnNode call && call.owner.equals(OPERATION) && call.name.equals("call")) {
            continue;
         }

         int opcode = at.getOpcode();
         if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
            return true;
         }

         if (at instanceof JumpInsnNode jump) {
            open.add(jump.label);
         } else if (at instanceof TableSwitchInsnNode choice) {
            open.addAll(choice.labels);
            open.add(choice.dflt);
         } else if (at instanceof LookupSwitchInsnNode choice) {
            open.addAll(choice.labels);
            open.add(choice.dflt);
         }

         if (opcode != Opcodes.GOTO && opcode != Opcodes.ATHROW && opcode != Opcodes.TABLESWITCH && opcode != Opcodes.LOOKUPSWITCH) {
            open.add(at.getNext());
         }
      }

      return false;
   }

   private static List<MixinReader.Place> places(String selector, List<String> targets, boolean inMiddle) {
      String text = selector.strip();
      Matcher lambda = LAMBDA.matcher(text);
      if (lambda.find()) {
         return all(targets, lambda.group(1), null, true);
      }

      if (text.startsWith("@MixinSquared:")) {
         return List.of();
      }

      if (!text.startsWith("/") && !text.startsWith("@")) {
         int bracket = text.indexOf(40);
         String descriptor = bracket < 0 ? null : text.substring(bracket);
         String name = bracket < 0 ? text : text.substring(0, bracket);
         List<String> owners = targets;
         int semicolon = name.indexOf(59);
         if (name.startsWith("L") && semicolon > 0) {
            owners = List.of(name.substring(1, semicolon).replace('/', '.'));
            name = name.substring(semicolon + 1);
         } else if (name.lastIndexOf(46) > 0) {
            owners = List.of(name.substring(0, name.lastIndexOf(46)).replace('/', '.'));
            name = name.substring(name.lastIndexOf(46) + 1);
         }

         if (name.contains("*") || name.contains("{") || name.contains("+") || name.isEmpty()) {
            String start = name.replaceAll("[*{+].*", "");
            name = start.isEmpty() ? "*" : start;
         }

         return all(owners, name, descriptor, inMiddle);
      } else {
         return all(targets, "*", null, inMiddle);
      }
   }

   private static List<MixinReader.Place> all(List<String> owners, String name, @Nullable String descriptor, boolean inMiddle) {
      return owners.stream().map(owner -> new MixinReader.Place(owner, name, descriptor, inMiddle)).toList();
   }

   private static boolean isAtEdge(String kind, AnnotationNode hook) {
      if (!kind.equals("WrapMethod") && !kind.equals("ModifyReturnValue")) {
         List<?> points = list(value(hook, "at"));
         return kind.equals("Inject") && !points.isEmpty() && points.stream().allMatch(point -> EDGES.contains(value((AnnotationNode)point, "value")));
      } else {
         return true;
      }
   }

   private static String called(AnnotationNode point) {
      String name = value(point, "target") instanceof String target ? target.replaceAll("[(:].*", "") : "";
      return name.substring(Math.max(name.lastIndexOf(59), name.lastIndexOf(46)) + 1);
   }

   private static @Nullable AnnotationNode annotation(@Nullable List<AnnotationNode> annotations, String descriptor) {
      if (annotations != null) {
         for (AnnotationNode annotation : annotations) {
            if (annotation.desc.equals(descriptor)) {
               return annotation;
            }
         }
      }

      return null;
   }

   private static @Nullable Object value(AnnotationNode annotation, String key) {
      if (annotation.values != null) {
         for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) {
               return annotation.values.get(i + 1);
            }
         }
      }

      return null;
   }

   private static List<?> list(@Nullable Object value) {
      return value == null ? List.of() : (value instanceof List<?> list ? list : List.of(value));
   }

   public record Mixin(
      String name,
      List<MixinReader.Place> touched,
      List<MixinReader.Place> replaced,
      List<MixinReader.Place> rewritten,
      List<MixinReader.Redirected> redirected,
      List<MixinReader.Redirected> wrapped,
      List<MixinReader.Redirected> passedOver
   ) {
      private Mixin(String name) {
         this(name, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
      }
   }

   public record Redirected(MixinReader.Place place, String called) {
      public boolean meets(MixinReader.Redirected other) {
         return !this.called.isEmpty() && this.called.equals(other.called) && this.place.meets(other.place);
      }
   }

   public record Place(String owner, String name, @Nullable String descriptor, boolean inMiddle) {
      private static final String ANY = "*";

      public boolean meets(MixinReader.Place other) {
         return this.owner.equals(other.owner)
            && (this.name.equals(other.name) || this.name.equals("*") || other.name.equals("*"))
            && (this.descriptor == null || other.descriptor == null || this.descriptor.equals(other.descriptor));
      }

      public boolean swallows(MixinReader.Place hook) {
         return this.meets(hook) && (hook.inMiddle || !this.inMiddle);
      }

      @Override
      public String toString() {
         return this.owner + "." + this.name;
      }
   }
}
