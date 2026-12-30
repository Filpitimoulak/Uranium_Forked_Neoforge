package dev.uranium.distant;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.util.CubicSpline;
import net.minecraft.util.CubicSpline.Constant;
import net.minecraft.util.CubicSpline.Multipoint;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.TilingMode;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction.CompileContext;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.DistanceToPointFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.GradientFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.NoiseFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.ShiftNoiseFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.SimpleDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.ShiftNoiseFunction.Shift;
import net.minecraft.world.level.levelgen.densityfunction.generator.ShiftNoiseFunction.ShiftB;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BlendDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.ClampFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.FindTopSurfaceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.IntervalSelectFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.LerpFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.PowFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RoundFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SliceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction.Coordinate;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction.Type;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction.Axis;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction.Mode;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import org.jspecify.annotations.Nullable;

final class FormulaWriter {
   private static final int Y = 2;
   private static final String NO_SHIFT = "vec3(0.0, 0.0, 0.0)";
   static final String SAMPLE = "height";
   /** Whole numbers, as in the game: far from the middle of the world floats are 2 blocks apart. The game's shader language leaves open what % does below zero. */
   private static final String PLACES = """
      ivec2 blockAt(vec2 at) {
      	ivec2 first = ivec2(texelFetch(Origins, piece * LAYERS + PLACE).xy);
      	return first + ivec2(floor(at + 0.5)) * int(texelFetch(Layers, Sizes.w + PLACE).x);
      }

      // How far a gradient has come that starts again after so many blocks, or runs back every second time.
      int along(int way, int size, bool back) {
      	bool under = way < 0;
      	int from = under ? -1 - way : way;
      	int rest = from % size;
      	bool odd = (from / size) % 2 == 1;
      	rest = under ? size - 1 - rest : rest;
      	return back && odd != under ? size - rest : rest;
      }

      """;
   /** Some cards divide a little less exactly than the processor. Beside a whole or a half number, rounding would then end one step off. */
   private static final String QUOTIENT = """
      float quotient(float a, float b) {
      	float value = a / b;
      	float near = floor(value * 2.0 + 0.5) / 2.0;
      	return near * b == a ? near : value;
      }

      """;
   private final CompileContext context;
   private final NoiseTables tables;
   private final CurveTable curves;
   private final int step;
   private final StringBuilder functions = new StringBuilder();
   private int names;
   private boolean hasPlaces;
   private boolean hasQuotient;

   FormulaWriter(CompileContext context, NoiseTables tables, CurveTable curves, int step) {
      this.context = context;
      this.tables = tables;
      this.curves = curves;
      this.step = step;
   }

   String functions() {
      return this.functions.toString();
   }

   static DensityFunction inline(DensityFunction function) {
      DensityFunction inside = DfRewriteRule.INLINE_REFERENCE.rewrite(function);
      return inside == function ? function : inline(inside);
   }

   private DensityFunction simple(DensityFunction original) {
      DensityFunction var2 = inline(original);

      return switch (var2) {
         case UpscaleFunction upscale when this.isExact(upscale) -> this.simple(upscale.input());
         case LerpFunction lerp when inline(lerp.alpha()) == SimpleDensityFunction.BLEND_ALPHA -> this.simple(lerp.second());
         case CacheFunction(DensityFunction input) -> this.simple(input);
         case BlendDensityFunction(DensityFunction input) -> this.simple(input);
         default -> {
            DensityFunction function = var2;
            yield function;
         }
      };
   }

   private static List<DensityFunction> inputs(DensityFunction function) {
      return switch (function) {
         case UnaryFunction unary -> List.of(unary.input());
         case BinaryFunction binary -> List.of(binary.left(), binary.right());
         case PowFunction pow -> List.of(pow.base(), pow.exponent());
         case RoundFunction round -> List.of(round.input(), round.multiple());
         case ClampFunction clamp -> List.of(clamp.input());
         case LerpFunction lerp -> List.of(lerp.alpha());
         case RangeChoiceFunction choice -> List.of(choice.input());
         case IntervalSelectFunction select -> List.of(select.input());
         case FindTopSurfaceFunction search -> List.of(search.upperBound());
         default -> List.of();
      };
   }

   private Set<DensityFunction> needs(DensityFunction original) {
      Set<DensityFunction> all = new LinkedHashSet<>();
      this.addNeeds(original, all);
      return all;
   }

   private void addNeeds(DensityFunction original, Set<DensityFunction> all) {
      DensityFunction function = this.simple(original);
      if (all.add(function)) {
         inputs(function).forEach(input -> this.addNeeds(input, all));
      }
   }

   private static boolean isOneNoise(Set<DensityFunction> needs) {
      return needs.stream()
            .allMatch(
               function -> function instanceof NoiseFunction
                  || function instanceof UnaryFunction
                  || function instanceof BinaryFunction
                  || function instanceof ConstantFunction
            )
         && needs.stream().filter(NoiseFunction.class::isInstance).count() == 1L;
   }

   static String number(double value) {
      String text = Float.toString((float)value);
      if (!Float.isFinite((float)value)) {
         throw new UnsupportedOperationException(text);
      } else {
         return value < 0.0 ? "(" + text + ")" : text;
      }
   }

   /** For numbers that stay whole on the card. The lowest one of all can't be written down there. */
   static String whole(int value) {
      return value == Integer.MIN_VALUE ? "(-2147483647 - 1)" : value < 0 ? "(" + value + ")" : Integer.toString(value);
   }

   private void needPlaces() {
      if (!this.hasPlaces) {
         this.hasPlaces = true;
         this.functions.append(PLACES.replace("PLACE", Integer.toString(this.tables.place())));
      }
   }

   private boolean isExact(UpscaleFunction upscale) {
      return this.isExact(upscale.x()) && this.isExact(upscale.y()) && this.isExact(upscale.z());
   }

   private boolean isExact(Axis axis) {
      return axis.mode() != Mode.B_SPLINE_CUBIC && this.step % axis.cellSize() == 0;
   }

   private record Batch(String name, String sample, String shift, List<String> layers) {
      String mark() {
         return "<" + this.name + ">\n";
      }

      String code() {
         int count = this.layers.size();
         String result = "float " + this.name + "[" + count + "];\n";
         String noise = "] = noise(at, " + this.sample + ", " + this.shift + ", ";
         return count == 1
            ? result + this.name + "[0" + noise + this.layers.getFirst() + ");\n"
            : result
               + "ivec2 "
               + this.name
               + "Layers["
               + count
               + "] = ivec2["
               + count
               + "]("
               + String.join(", ", this.layers)
               + ");\nfor (int i = 0; i < "
               + count
               + " * Once; i++) {\n"
               + this.name
               + "[i"
               + noise
               + this.name
               + "Layers[i]);\n}\n";
      }
   }

   final class Block {
      private final FormulaWriter.@Nullable Block outside;
      private final StringBuilder code = new StringBuilder();
      private final Map<DensityFunction, String> known = new HashMap<>();
      private final Map<String, FormulaWriter.Batch> batches = new LinkedHashMap<>();
      private final @Nullable String height;
      private final @Nullable Function<DensityFunction, String> flat;

      Block(FormulaWriter.@Nullable Block outside, @Nullable String height, @Nullable Function<DensityFunction, String> flat) {
         this.outside = outside;
         this.height = height;
         this.flat = flat;
      }

      FormulaWriter.Block inside() {
         return FormulaWriter.this.new Block(this, this.height, this.flat);
      }

      private @Nullable String find(DensityFunction function) {
         String name = this.known.get(function);
         return name == null && this.outside != null ? this.outside.find(function) : name;
      }

      void know(DensityFunction function, String name) {
         this.known.put(function, name);
      }

      void line(String text) {
         this.code.append(text).append('\n');
      }

      private String name(String value) {
         String name = "v" + FormulaWriter.this.names++;
         this.line("float " + name + " = " + value + ";");
         return name;
      }

      String code() {
         String text = this.code.toString();

         for (FormulaWriter.Batch batch : this.batches.values()) {
            text = text.replace(batch.mark(), batch.code());
         }

         return text;
      }

      private String batch(String key, String shift, String layers) {
         FormulaWriter.Batch batch = this.batches.get(key);
         if (batch == null) {
            batch = new FormulaWriter.Batch("b" + FormulaWriter.this.names++, "height".equals(this.height) ? "k" : "0", shift, new ArrayList<>());
            this.batches.put(key, batch);
            this.code.append(batch.mark());
         }

         if (!batch.layers.contains(layers)) {
            batch.layers.add(layers);
         }

         return batch.name + "[" + batch.layers.indexOf(layers) + "]";
      }

      String write(DensityFunction original) {
         DensityFunction function = FormulaWriter.inline(original);
         switch (function) {
            case ConstantFunction constant:
               return FormulaWriter.number(constant.value());
            case SimpleDensityFunction simple:
               return FormulaWriter.number(simple == SimpleDensityFunction.BLEND_ALPHA ? 1.0 : 0.0);
            case CacheFunction(DensityFunction input):
               return this.write(input);
            case BlendDensityFunction(DensityFunction input):
               return this.write(input);
            default:
               String name = this.find(function);
               if (name == null) {
                  name = this.flat != null && (function.domainAxes() & 2) == 0 ? this.flat.apply(function) : this.make(function);
                  this.known.put(function, name);
               }

               return name;
         }
      }

      private String make(DensityFunction function) {
         return switch (function) {
            case UnaryFunction(Type type, DensityFunction input) -> this.make(type, this.write(input));
            case BinaryFunction(net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction.Type type, DensityFunction left, DensityFunction right) -> this.make(
               type, this.write(left), this.write(right)
            );
            case PowFunction pow -> this.power(pow);
            case RoundFunction(RoundFunction.Type type, DensityFunction input, DensityFunction multiple) -> this.round(type, input, multiple);
            case ClampFunction(DensityFunction input, float min, float max) -> this.name(
               "clamp(" + this.write(input) + ", " + FormulaWriter.number(min) + ", " + FormulaWriter.number(max) + ")"
            );
            case LerpFunction(DensityFunction alpha, DensityFunction first, DensityFunction second) -> this.lerp(alpha, first, second);
            case RangeChoiceFunction(DensityFunction input, float min, float max, DensityFunction inside, DensityFunction outside) -> {
               String var67 = this.write(input);
               Stream.of(inside, outside)
                  .map(FormulaWriter.this::needs)
                  .filter(FormulaWriter::isOneNoise)
                  .flatMap(Collection::stream)
                  .filter(NoiseFunction.class::isInstance)
                  .forEach(this::write);
               yield this.choose(
                  List.of(var67 + " >= " + FormulaWriter.number(min) + " && " + var67 + " < " + FormulaWriter.number(max)), List.of(inside, outside)
               );
            }
            case IntervalSelectFunction select -> {
               String value = this.write(select.input());
               List<String> conditions = select.thresholds()
                  .doubleStream()
                  .mapToObj(threshold -> value + " < " + FormulaWriter.number((float)threshold))
                  .toList();
               String noise = this.chooseNoise(value, conditions, select.functions());
               yield noise != null ? noise : this.choose(conditions, select.functions());
            }
            case SplineFunction(CubicSpline<Coordinate> spline) -> spline instanceof Constant
               ? this.spline(spline)
               : this.name("curve(" + this.spline(spline) + ")");
            case GradientFunction gradient -> this.gradient(gradient);
            case DistanceToPointFunction distance -> this.distance(distance);
            case SliceFunction slice -> this.slice(slice);
            case NoiseFunction noise -> this.noise(noise);
            case ShiftNoiseFunction shift -> this.shift(shift);
            case BlendedNoise noise -> this.terrain(noise);
            case UpscaleFunction upscale -> this.upscale(upscale);
            case FindTopSurfaceFunction search -> this.search(search);
            default -> throw new UnsupportedOperationException(function.toString());
         };
      }

      private String make(Type type, String a) {
         return this.name(switch (type) {
            case ABS -> "abs(" + a + ")";
            case SQUARE -> a + " * " + a;
            case CUBE -> a + " * " + a + " * " + a;
            case SQRT -> "sqrt(" + a + ")";
            case HALF_NEGATIVE -> a + " > 0.0 ? " + a + " : " + a + " * 0.5";
            case QUARTER_NEGATIVE -> a + " > 0.0 ? " + a + " : " + a + " * 0.25";
            case RECIPROCAL -> "1.0 / " + a;
            case NEGATE -> "-(" + a + ")";
            case SQUEEZE -> "squeeze(" + a + ")";
            case LOG -> "log(" + a + ")";
            case SIGN -> "sign(" + a + ")";
         });
      }

      private String make(net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction.Type type, String a, String b) {
         return this.name(switch (type) {
            case ADD -> a + " + " + b;
            case SUB -> a + " - " + b;
            case MUL -> a + " * " + b;
            case DIV -> a + " == 0.0 ? 0.0 : " + a + " / " + b;
            case MIN -> "min(" + a + ", " + b + ")";
            case MAX -> "max(" + a + ", " + b + ")";
         });
      }

      /** GLSL only knows powers of numbers above zero. What could need another one stays with the processor. */
      private String power(PowFunction pow) {
         float lowest = pow.base().range().min();
         if (FormulaWriter.this.simple(pow.exponent()) instanceof ConstantFunction(float exponent)) {
            // The game does these without a power, too.
            Type known = switch (Float.toString(Math.abs(exponent))) {
               case "0.5" -> Type.SQRT;
               case "2.0" -> Type.SQUARE;
               case "3.0" -> Type.CUBE;
               default -> null;
            };
            if (known != null || Math.abs(exponent) == 1.0F) {
               String base = this.write(pow.base());
               String value = known == null ? base : this.make(known, base);
               return exponent > 0.0F ? value : this.make(Type.RECIPROCAL, value);
            }

            if (lowest >= 0.0F && exponent > 0.0F) {
               String base = this.write(pow.base());
               return this.name(base + " > 0.0 ? pow(" + base + ", " + FormulaWriter.number(exponent) + ") : 0.0");
            }
         }

         if (lowest > 0.0F) {
            return this.name("pow(" + this.write(pow.base()) + ", " + this.write(pow.exponent()) + ")");
         }

         throw new UnsupportedOperationException("A power of numbers that can be zero or less: " + pow);
      }

      private String round(RoundFunction.Type type, DensityFunction input, DensityFunction multiple) {
         String value = this.write(input);
         String each = this.write(multiple);
         boolean one = each.equals(FormulaWriter.number(1.0));
         if (!one && !FormulaWriter.this.hasQuotient) {
            FormulaWriter.this.hasQuotient = true;
            FormulaWriter.this.functions.append(QUOTIENT);
         }

         String steps = one ? value : this.name(each + " == 0.0 ? 0.0 : quotient(" + value + ", " + each + ")");
         String whole = this.name(switch (type) {
            case FLOOR -> "floor(" + steps + ")";
            // As in Java: a half goes up, also below zero.
            case ROUND -> "floor(" + steps + ") + step(0.5, " + steps + " - floor(" + steps + "))";
            case CEIL -> "ceil(" + steps + ")";
            case TRUNCATE -> "trunc(" + steps + ")";
         });
         return one ? whole : this.name(each + " == 0.0 ? " + value + " : " + whole + " * " + each);
      }

      private String lerp(DensityFunction alpha, DensityFunction first, DensityFunction second) {
         String share = this.write(alpha);
         if (!share.equals(FormulaWriter.number(1.0)) && !share.equals(FormulaWriter.number(0.0))) {
            String from = this.name("0.0");
            String to = this.name("0.0");
            this.line(this.when("if (" + share + " != 1.0)", first, from));
            this.line(this.when("if (" + share + " != 0.0)", second, to));
            return this.name("mix(" + from + ", " + to + ", " + share + ")");
         } else {
            return this.write(share.equals(FormulaWriter.number(1.0)) ? second : first);
         }
      }

      private String choose(List<String> conditions, List<DensityFunction> functions) {
         Set<DensityFunction> common = FormulaWriter.this.needs(functions.getFirst());
         functions.forEach(function -> common.retainAll(FormulaWriter.this.needs(function)));
         this.writeThose(common, functions.getFirst());
         String result = this.name("0.0");
         StringBuilder all = new StringBuilder();

         for (int i = 0; i < functions.size(); i++) {
            all.append(this.when((i > 0 ? " else " : "") + (i < conditions.size() ? "if (" + conditions.get(i) + ")" : ""), functions.get(i), result));
         }

         this.line(all.toString());
         return result;
      }

      private void writeThose(Set<DensityFunction> wanted, DensityFunction original) {
         DensityFunction function = FormulaWriter.this.simple(original);
         if (!(function instanceof ConstantFunction)) {
            if (wanted.contains(function)) {
               this.write(function);
            } else {
               FormulaWriter.inputs(function).forEach(input -> this.writeThose(wanted, input));
            }
         }
      }

      private @Nullable String chooseNoise(String value, List<String> conditions, List<DensityFunction> functions) {
         StringBuilder layers = new StringBuilder();
         StringBuilder strengths = new StringBuilder();

         for (int i = 0; i < functions.size(); i++) {
            DensityFunction function = FormulaWriter.this.simple(functions.get(i));
            float strength = 1.0F;
            if (function instanceof BinaryFunction(net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction.Type type, DensityFunction left, DensityFunction right)
               && type == net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction.Type.MUL) {
               boolean first = FormulaWriter.this.simple(left) instanceof ConstantFunction;
               if (!(FormulaWriter.this.simple(first ? left : right) instanceof ConstantFunction constant)) {
                  return null;
               }

               strength = constant.value();
               function = FormulaWriter.this.simple(first ? right : left);
            }

            if (!(function instanceof NoiseFunction noise) || !this.shift(noise).equals("vec3(0.0, 0.0, 0.0)")) {
               return null;
            }

            String condition = i < conditions.size() ? conditions.get(i) + " ? " : "";
            String next = i < conditions.size() ? " : " : "";
            layers.append(condition).append("ivec2(").append(this.layers(noise)).append(')').append(next);
            strengths.append(condition).append(FormulaWriter.number(strength)).append(next);
         }

         return this.name(this.batch(value, "vec3(0.0, 0.0, 0.0)", layers.toString()) + " * (" + strengths + ")");
      }

      private String when(String condition, DensityFunction function, String result) {
         FormulaWriter.Block inside = this.inside();
         String value = inside.write(function);
         return condition + " {\n" + inside.code() + result + " = " + value + ";\n}";
      }

      private String spline(CubicSpline<Coordinate> spline) {
         return switch (spline) {
            case Constant(float value) -> FormulaWriter.number(value);
            case Multipoint<Coordinate> points -> {
               List<DensityFunction> coordinates = new ArrayList<>();
               points.forEachCoordinate(coordinate -> {
                  if (!coordinates.contains(coordinate.function())) {
                     coordinates.add(coordinate.function());
                  }
               });
               if (coordinates.size() > 4) {
                  throw new UnsupportedOperationException("A curve that goes by " + coordinates.size() + " things");
               }

               List<String> values = new ArrayList<>(coordinates.stream().map(this::write).toList());

               while (values.size() < 4) {
                  values.add(FormulaWriter.number(0.0));
               }

               yield FormulaWriter.this.curves.add(points, coordinates) + ", vec4(" + String.join(", ", values) + ")";
            }
            default -> throw new MatchException(null, null);
         };
      }

      void prepareCurves(Collection<DensityFunction> functions) {
         List<DensityFunction> curves = functions.stream()
            .flatMap(function -> FormulaWriter.this.needs(function).stream())
            .filter(function -> function instanceof SplineFunction(CubicSpline<Coordinate> spline) && spline instanceof Multipoint)
            .distinct()
            .toList();
         if (!curves.isEmpty()) {
            List<String> starts = new ArrayList<>();
            List<String> places = new ArrayList<>();

            for (DensityFunction curve : curves) {
               String[] parts = this.spline(((SplineFunction)curve).spline()).split(", ", 2);
               starts.add(parts[0]);
               places.add(parts[1]);
            }

            int count = curves.size();
            String name = "b" + FormulaWriter.this.names++;
            this.line("int " + name + "Starts[" + count + "] = int[" + count + "](" + String.join(", ", starts) + ");");
            this.line("vec4 " + name + "Places[" + count + "] = vec4[" + count + "](" + String.join(", ", places) + ");");
            this.line("float " + name + "[" + count + "];");
            this.line("for (int i = 0; i < " + count + " * Once; i++) {\n" + name + "[i] = curve(" + name + "Starts[i], " + name + "Places[i]);\n}");

            for (int i = 0; i < count; i++) {
               this.know(curves.get(i), name + "[" + i + "]");
            }
         }
      }

      /** The block along an axis, as a whole number. */
      private String block(Direction.Axis axis) {
         if (axis == Direction.Axis.Y) {
            return "int(floor(" + this.height + " + 0.5))";
         }

         FormulaWriter.this.needPlaces();
         return "blockAt(at)." + (axis == Direction.Axis.X ? "x" : "y");
      }

      private String gradient(GradientFunction gradient) {
         boolean up = gradient.axis() == Direction.Axis.Y;
         if (up && this.height == null) {
            throw new UnsupportedOperationException(gradient.toString());
         }

         int from = gradient.fromCoordinate().resolve(FormulaWriter.this.context);
         int to = gradient.toCoordinate().resolve(FormulaWriter.this.context);
         to = from == to ? from + 1 : to;
         int range = to - from;
         float each = (gradient.toValue() - gradient.fromValue()) / range;
         String start = FormulaWriter.number(gradient.fromValue());
         if (gradient.tiling() != TilingMode.CLAMP_TO_EDGE) {
            // Counted backwards if it runs that way, so that the card only divides by numbers above zero.
            int size = Math.abs(range);
            if (size <= 0) {
               throw new UnsupportedOperationException(gradient.toString());
            }

            FormulaWriter.this.needPlaces();
            String block = this.block(gradient.axis());
            String way = range < 0 ? FormulaWriter.whole(from) + " - " + block : block + " - " + FormulaWriter.whole(from);
            boolean back = gradient.tiling() == TilingMode.MIRRORED_REPEAT;
            return this.name(
               start + " + float(along(" + way + ", " + size + ", " + back + ")) * " + FormulaWriter.number(range < 0 ? -each : each)
            );
         } else if (!up) {
            String block = "clamp(" + this.block(gradient.axis()) + ", " + FormulaWriter.whole(Math.min(from, to)) + ", " + FormulaWriter.whole(Math.max(from, to)) + ")";
            return this.name(start + " + float(" + block + " - " + FormulaWriter.whole(from) + ") * " + FormulaWriter.number(each));
         } else {
            return this.name(
               start
                  + " + (clamp("
                  + this.height
                  + ", "
                  + FormulaWriter.number(Math.min(from, to))
                  + ", "
                  + FormulaWriter.number(Math.max(from, to))
                  + ") - "
                  + FormulaWriter.number(from)
                  + ") * "
                  + FormulaWriter.number(each)
            );
         }
      }

      private String distance(DistanceToPointFunction distance) {
         if (this.height == null) {
            throw new UnsupportedOperationException(distance.toString());
         }

         // Taken from each other as whole numbers, and only the way that is left becomes a float, as in the game.
         String way = "w" + FormulaWriter.this.names++;
         String place = FormulaWriter.whole(distance.point().getX())
            + " - "
            + this.block(Direction.Axis.X)
            + ", "
            + FormulaWriter.whole(distance.point().getY())
            + " - "
            + this.block(Direction.Axis.Y)
            + ", "
            + FormulaWriter.whole(distance.point().getZ())
            + " - "
            + this.block(Direction.Axis.Z);
         this.line("vec3 " + way + " = abs(vec3(ivec3(" + place + ")));");
         String length = switch (distance.metric()) {
            case EUCLIDEAN -> "sqrt(dot(_, _))";
            case EUCLIDEAN_SQUARED -> "dot(_, _)";
            case MANHATTAN -> "_.x + _.y + _.z";
            case CHEBYSHEV -> "max(max(_.x, _.y), _.z)";
         };
         return this.name(length.replace("_", way));
      }

      private String slice(SliceFunction slice) {
         if ((slice.input().domainAxes() & DensityFunction.axesFrom(slice.axis())) == 0) {
            return this.write(slice.input());
         }

         // Another column would need noises at places that the tables don't have. Another height is one more block of text, with that height in it.
         if (slice.axis() != Direction.Axis.Y || this.height != null) {
            throw new UnsupportedOperationException(slice.toString());
         }

         FormulaWriter.Block inside = FormulaWriter.this.new Block(this, FormulaWriter.number(slice.coordinate()), this::write);
         String value = inside.write(slice.input());
         this.line(inside.code());
         return this.name(value);
      }

      private String noise(NoiseFunction noise) {
         String shift = this.shift(noise);
         return this.name(this.batch(shift, shift, "ivec2(" + this.layers(noise) + ")"));
      }

      private String shift(NoiseFunction noise) {
         return "vec3(" + this.write(noise.shiftX()) + ", " + this.write(noise.shiftY()) + ", " + this.write(noise.shiftZ()) + ")";
      }

      private String layers(NoiseFunction noise) {
         if (this.height != null && noise.yScale() != 0.0 && !this.height.equals("height")) {
            throw new UnsupportedOperationException("Noise at a height that is no sample: " + noise);
         } else {
            return FormulaWriter.this.tables.add(FormulaWriter.this.context.createNoiseSampler(noise.noise()), noise.xzScale(), noise.yScale(), false);
         }
      }

      private String shift(ShiftNoiseFunction shift) {
         // Only this one also goes by the height, and the card knows noises at the heights of its samples alone.
         boolean tall = shift instanceof Shift;
         if (tall && !SAMPLE.equals(this.height)) {
            throw new UnsupportedOperationException("Noise at a height that is no sample: " + shift);
         }

         String layers = FormulaWriter.this.tables
            .add(FormulaWriter.this.context.createNoiseSampler(shift.offsetNoise()), 0.25, tall ? 0.25 : 0.0, shift instanceof ShiftB);
         return this.name(this.batch("vec3(0.0, 0.0, 0.0)", "vec3(0.0, 0.0, 0.0)", "ivec2(" + layers + ")") + " * " + FormulaWriter.number(4.0));
      }

      private String terrain(BlendedNoise noise) {
         if (!"height".equals(this.height)) {
            throw new UnsupportedOperationException("Terrain noise at a height that is no sample");
         } else {
            return this.name(
               "terrain(at, k, "
                  + FormulaWriter.this.tables.add(noise, noise.createFbmSet(FormulaWriter.this.context.createRandom(BlendedNoise.NOISE_SEED)))
                  + ")"
            );
         }
      }

      private String upscale(UpscaleFunction upscale) {
         if (FormulaWriter.this.isExact(upscale)) {
            return this.write(upscale.input());
         } else {
            Axis x = upscale.x();
            if (this.height == null
               && (upscale.input().domainAxes() & 2) == 0
               && x.equals(upscale.z())
               && x.mode() == Mode.INTERPOLATE_LINEAR
               && x.cellSize() % FormulaWriter.this.step == 0) {
               return this.corners(upscale.input(), x.cellSize() / FormulaWriter.this.step);
            } else {
               throw new UnsupportedOperationException(upscale.toString());
            }
         }
      }

      private String corners(DensityFunction input, int columns) {
         FormulaWriter.Block body = FormulaWriter.this.new Block(null, null, null);
         body.prepareCurves(List.of(input));
         String value = body.write(input);
         int id = FormulaWriter.this.names++;
         String wide = FormulaWriter.number(columns);
         FormulaWriter.this.functions
            .append("float corner")
            .append(id)
            .append("(vec2 at) {\n")
            .append(body.code())
            .append("return ")
            .append(value)
            .append(";\n}\n\n");
         this.line("vec2 from" + id + " = Far ? at : floor((at + Phase) / " + wide + ") * " + wide + " - Phase;");
         this.line("vec2 share" + id + " = Far ? vec2(0.0) : (at - from" + id + ") / " + wide + ";");
         this.line("vec4 corners" + id + " = vec4(0.0);");
         this.line(
            "for (int i = 0; i < (Far ? 1 : 4) * Once; i++) {\ncorners"
               + id
               + "[i] = corner"
               + id
               + "(from"
               + id
               + " + vec2(i & 1, i >> 1) * "
               + wide
               + ");\n}"
         );
         return this.name("mix(mix(corners_.x, corners_.y, share_.x), mix(corners_.z, corners_.w, share_.x), share_.y)".replace("_", Integer.toString(id)));
      }

      private String search(FindTopSurfaceFunction search) {
         this.prepareCurves(List.of(search.upperBound(), search.density()));
         String lowest = FormulaWriter.number(search.lowerBound());
         String step = FormulaWriter.number(search.cellHeight());
         String result = this.name(lowest);
         String top = this.name("floor(" + this.write(search.upperBound()) + " / " + step + ") * " + step);
         String height = "y" + FormulaWriter.this.names++;
         FormulaWriter.Block inside = FormulaWriter.this.new Block(this, height, this::write);
         String value = inside.write(search.density());
         this.line(
            "for (float "
               + height
               + " = "
               + top
               + "; "
               + top
               + " > "
               + lowest
               + " && "
               + height
               + " >= "
               + lowest
               + "; "
               + height
               + " -= "
               + step
               + ") {\n"
               + inside.code()
               + "if ("
               + value
               + " > 0.0) {\n"
               + result
               + " = "
               + height
               + ";\nbreak;\n}\n}"
         );
         return result;
      }
   }
}
