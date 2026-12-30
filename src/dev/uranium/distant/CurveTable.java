package dev.uranium.distant;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.CubicSpline;
import net.minecraft.util.CubicSpline.Constant;
import net.minecraft.util.CubicSpline.Multipoint;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction.Coordinate;

final class CurveTable {
   static final int NUMBERS = 4;
   private final List<float[]> entries = new ArrayList<>();
   private final Map<CurveTable.Known, Integer> known = new HashMap<>();
   private int depth;

   int add(Multipoint<Coordinate> curve, List<DensityFunction> coordinates) {
      this.depth = Math.max(this.depth, depth(curve));
      return this.put(curve, List.copyOf(coordinates));
   }

   private int put(Multipoint<Coordinate> curve, List<DensityFunction> coordinates) {
      CurveTable.Known key = new CurveTable.Known(curve, coordinates);
      Integer before = this.known.get(key);
      if (before != null) {
         return before;
      }

      List<float[]> points = new ArrayList<>();

      for (int i = 0; i < curve.locations().length; i++) {
         float height = 0.0F;
         float inside = -1.0F;
         CubicSpline var9 = curve.values().get(i);

         while (true) {
            switch (var9) {
               case Constant(float value):
                  height = value;
                  break;
               case Multipoint next:
                  inside = this.put(next, coordinates);
                  break;
               default:
                  throw new MatchException(null, null);
            }

            points.add(new float[]{curve.locations()[i], height, curve.derivatives()[i], inside});
            break;
         }
      }

      int at = this.entries.size();
      this.entries.add(new float[]{coordinates.indexOf(curve.coordinate().function()), points.size(), 0.0F, 0.0F});
      this.entries.addAll(points);
      this.known.put(key, at);
      return at;
   }

   private static int depth(CubicSpline<Coordinate> curve) {
      return curve instanceof Multipoint<Coordinate> points ? 1 + points.values().stream().mapToInt(CurveTable::depth).max().orElse(0) : 0;
   }

   int count() {
      return this.entries.size();
   }

   void write(FloatBuffer out) {
      this.entries.forEach(out::put);
   }

   String functions() {
      return "float curve(int start, vec4 places) {\n\t// Where each curve begins, the point to the right of the place, and the height at the point to the left.\n\tint at[DEPTH];\n\tint point[DEPTH];\n\tfloat low[DEPTH];\n\tat[0] = start;\n\tpoint[0] = 0;\n\tint depth = 0;\n\tfloat height = 0.0;\n\twhile (depth >= 0) {\n\t\tint begin = at[depth];\n\t\tint right = point[depth];\n\t\tvec4 curve = texelFetch(Curves, begin);\n\t\tfloat place = places[int(curve.x)];\n\t\tint last = begin + int(curve.y);\n\t\tvec4 next;\n\t\tif (right == 0) {\n\t\t\tright = begin + 1;\n\t\t\twhile (right <= last && place >= texelFetch(Curves, right).x) {\n\t\t\t\tright++;\n\t\t\t}\n\n\t\t\tpoint[depth] = right;\n\t\t\tnext = texelFetch(Curves, max(right - 1, begin + 1));\n\t\t} else {\n\t\t\t// The height of a curve inside this one has been found. A right side below zero has had its left side already.\n\t\t\tbool both = right < 0;\n\t\t\tright = abs(right);\n\t\t\tvec4 before = texelFetch(Curves, max(right - 1, begin + 1));\n\t\t\tif (right == begin + 1 || right > last) {\n\t\t\t\theight += before.z * (place - before.x);\n\t\t\t\tdepth--;\n\t\t\t\tcontinue;\n\t\t\t}\n\n\t\t\tvec4 after = texelFetch(Curves, right);\n\t\t\tif (both) {\n\t\t\t\tfloat wide = after.x - before.x;\n\t\t\t\tfloat tall = height - low[depth];\n\t\t\t\tfloat along = (place - before.x) / wide;\n\t\t\t\theight = mix(low[depth], height, along) + along * (1.0 - along) * mix(before.z * wide - tall, tall - after.z * wide, along);\n\t\t\t\tdepth--;\n\t\t\t\tcontinue;\n\t\t\t}\n\n\t\t\tlow[depth] = height;\n\t\t\tpoint[depth] = -right;\n\t\t\tnext = after;\n\t\t}\n\n\t\tif (next.w < 0.0) {\n\t\t\theight = next.y;\n\t\t} else {\n\t\t\tdepth++;\n\t\t\tat[depth] = int(next.w);\n\t\t\tpoint[depth] = 0;\n\t\t}\n\t}\n\n\treturn height;\n}\n\n"
         .replace("DEPTH", Integer.toString(Math.max(1, this.depth)));
   }

   private record Known(CubicSpline<Coordinate> curve, List<DensityFunction> coordinates) {
   }
}
