package dev.uranium.distant;

import java.util.function.Supplier;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BlendDensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.ClampFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.IntervalSelectFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.LerpFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.PowFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;

/**
 * The game's formulas for its terrain, rewritten for columns that lie far apart. The game asks for whole chunks, where neighbours
 * share most of the work. Here every column stands alone, so other things pay off: what does not depend on the height is worked out
 * for the whole tile in one go, and smoothing between samples that no column lies between is left out.
 *
 * <p>Each thread needs formulas of its own, because they remember which column they are at.
 */
final class LandFormula {
	private static final int Y = DensityFunction.AXIS_Y;

	private final RandomState state;
	private final int step;
	private final int stepY;
	private final int leftOut;
	/** In the order in which they were found, because the programs for the graphics card have to stay the same. */
	private final Map<DensityFunction, FlatValue> flat = new LinkedHashMap<>();
	/** Formulas use the same thing in several places. All of them have to share one memory of it. */
	private final Map<DensityFunction, LastValue> last = new HashMap<>();
	private final Map<LastValue, LastValue> hurried = new IdentityHashMap<>();
	private final Place place = new Place();

	/** Where the formulas are at. */
	private static final class Place {
		int column;
		/** Goes up with every step, so that nobody takes an old value for a new one. */
		int steps;
	}

	/**
	 * @param step    all columns are at multiples of this
	 * @param stepY   all heights are at multiples of this
	 * @param leftOut how many of the finest layers of the terrain noise to leave out
	 */
	LandFormula(RandomState state, int step, int stepY, int leftOut) {
		this.state = state;
		this.step = step;
		this.stepY = stepY;
		this.leftOut = leftOut;
	}

	/** The same values as the game's formula, apart from the layers left out. */
	DensitySampler exact(DensityFunction function) {
		return this.compile(this.rewrite(function));
	}

	/** The same for ground. For air it stops as soon as that is clear, and gives a rough value that is not above zero. */
	DensitySampler quick(DensityFunction function) {
		return this.compile(this.hurry(this.rewrite(function)));
	}

	private DensitySampler compile(DensityFunction function) {
		return function.compileSampler(this.state.densityFunctionCompiler.context);
	}

	/** Works out everything that is the same at all heights, for all these columns. */
	void prepare(SamplerContext context, DensityVolume columns) {
		try (ScopedDensityBuffer buffer = context.acquireBuffer(columns)) {
			for (FlatValue value : this.flat.values()) {
				if (value.values.length < columns.size()) {
					value.values = new float[columns.size()];
				}

				value.game.sampleVolume(context, buffer, columns);
				for (int i = 0; i < columns.size(); i++) {
					value.values[i] = buffer.get(i);
				}
			}
		}
	}

	/** Takes everything that would have to be prepared from somewhere else. */
	void prepare(int columns, Numbers numbers) {
		this.flat.forEach((function, value) -> {
			if (value.values.length < columns) {
				value.values = new float[columns];
			}

			numbers.write(function, value.values);
		});
	}

	/** Knows what a formula gives at each column. */
	interface Numbers {
		void write(DensityFunction function, float[] values);
	}

	/** Everything that {@link #prepare} works out. */
	List<DensityFunction> flats() {
		return List.copyOf(this.flat.keySet());
	}

	/** What was worked out for one of the columns. */
	float flat(DensityFunction function, int column) {
		return this.flat.get(function).values[column];
	}

	/** Goes to one of the columns that were prepared. After this, only ask for places in it. */
	void goTo(int column) {
		this.place.column = column;
		this.place.steps++;
	}

	private DensityFunction rewrite(DensityFunction original) {
		DensityFunction function = DfRewriteRule.INLINE_REFERENCE.rewrite(original);
		if (function != original) {
			return this.rewrite(function);
		}

		if (function instanceof ConstantFunction) {
			return function;
		}

		if ((function.domainAxes() & Y) == 0) {
			return this.flat.computeIfAbsent(function, key -> new FlatValue(key, this.state.getSampler(key), this.place));
		}

		return switch (function) {
			case UpscaleFunction upscale when this.isExact(upscale.x(), this.step) && this.isExact(upscale.y(), this.stepY) && this.isExact(upscale.z(), this.step) -> this.rewrite(upscale.input());
			case BlendedNoise noise -> new TerrainNoise(noise, this.leftOut);
			case CacheFunction(DensityFunction input) -> this.last.computeIfAbsent(input, key -> new LastValue(this.place)).of(() -> this.rewrite(input));
			case BinaryFunction _, UnaryFunction _, LerpFunction _, ClampFunction _, RangeChoiceFunction _, IntervalSelectFunction _, SplineFunction _, PowFunction _, BlendDensityFunction _ ->
					function.rewriteChildren(this::rewrite);
			// Others may ask for their inputs at other columns.
			default -> new GameValue(function, this.state.getSampler(function));
		};
	}

	/** Whether all our places are samples, so that there is nothing to smooth. */
	private boolean isExact(UpscaleFunction.Axis axis, int step) {
		return axis.mode() != UpscaleFunction.Mode.B_SPLINE_CUBIC && step % axis.cellSize() == 0;
	}

	/** Follows the formula inwards for as long as a higher value inside can only mean a higher value outside. */
	private DensityFunction hurry(DensityFunction function) {
		return switch (function) {
			case LastValue value -> this.hurried.computeIfAbsent(value, key -> new LastValue(this.place)).of(() -> this.hurry(value.input));
			case BlendDensityFunction(DensityFunction input) -> new BlendDensityFunction(this.hurry(input));
			case UnaryFunction(UnaryFunction.Type type, DensityFunction input) when keepsOrder(type) -> new UnaryFunction(type, this.hurry(input));
			case LerpFunction(DensityFunction alpha, DensityFunction first, DensityFunction second) when alpha.range().min() >= 0 && alpha.range().max() <= 1 ->
					new LerpFunction(alpha, this.hurry(first), this.hurry(second));
			case RangeChoiceFunction(DensityFunction input, float min, float max, DensityFunction inside, DensityFunction outside) when min < -1000 && max > 0 ->
					new RangeChoiceFunction(this.hurrySum(input), min, max, this.hurry(inside), this.hurry(outside));
			case BinaryFunction(BinaryFunction.Type type, DensityFunction left, DensityFunction right) -> switch (type) {
				case ADD -> left instanceof TerrainNoise || right instanceof TerrainNoise ? this.hurrySum(function) : new BinaryFunction(type, this.hurry(left), this.hurry(right));
				case MIN -> new QuickMin(this.hurry(left), this.hurry(right));
				case MAX -> new BinaryFunction(type, this.hurry(left), this.hurry(right));
				case MUL -> right instanceof ConstantFunction && right.range().min() >= 0 ? new BinaryFunction(type, this.hurry(left), right) : function;
				default -> function;
			};
			default -> function;
		};
	}

	/** Something plus the terrain noise. When this is not exact, then the result is not above zero, so ranges above zero still work. */
	private DensityFunction hurrySum(DensityFunction function) {
		if (function instanceof LastValue value) {
			return this.hurrySum(value.input) == value.input ? value : this.hurry(value);
		}

		if (function instanceof BinaryFunction(BinaryFunction.Type type, DensityFunction left, DensityFunction right) && type == BinaryFunction.Type.ADD) {
			return right instanceof TerrainNoise noise ? new QuickSum(left, noise) : left instanceof TerrainNoise noise ? new QuickSum(right, noise) : function;
		}

		return function;
	}

	private static boolean keepsOrder(UnaryFunction.Type type) {
		return switch (type) {
			case CUBE, HALF_NEGATIVE, QUARTER_NEGATIVE, SQUEEZE -> true;
			default -> false;
		};
	}

	/** Something that is the same at all heights and was worked out before. */
	private static final class FlatValue implements LandFunction, PointSampler {
		private final DensityFunction function;
		private final DensitySampler game;
		private final Place place;
		private float[] values = {};

		FlatValue(DensityFunction function, DensitySampler game, Place place) {
			this.function = function;
			this.game = game;
			this.place = place;
		}

		@Override
		public float sampleValue(SamplerContext context, int x, int y, int z) {
			return this.values[this.place.column];
		}

		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			return this;
		}

		@Override
		public DensityFunction like() {
			return this.function;
		}
	}

	/** Leaves it all to the game. */
	private record GameValue(DensityFunction like, DensitySampler game) implements LandFunction {
		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			return this.game;
		}
	}

	/** Remembers the last value. */
	private static final class LastValue implements LandFunction, PointSampler {
		private final Place place;
		private DensityFunction input;
		private DensitySampler sampler;
		private int steps = -1;
		private int y;
		private float value;

		LastValue(Place place) {
			this.place = place;
		}

		LastValue of(Supplier<DensityFunction> input) {
			if (this.input == null) {
				this.input = input.get();
			}

			return this;
		}

		@Override
		public float sampleValue(SamplerContext samples, int x, int y, int z) {
			if (this.steps != this.place.steps || this.y != y) {
				this.value = this.sampler.sampleValue(samples, x, y, z);
				this.steps = this.place.steps;
				this.y = y;
			}

			return this.value;
		}

		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			if (this.sampler == null) {
				this.sampler = this.input.compileSampler(context);
			}

			return this;
		}

		@Override
		public DensityFunction like() {
			return this.input;
		}
	}

	/** Looks at the second formula only if the first is above zero. */
	private record QuickMin(DensityFunction first, DensityFunction second) implements LandFunction {
		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			DensitySampler first = this.first.compileSampler(context);
			DensitySampler second = this.second.compileSampler(context);
			return (PointSampler) (samples, x, y, z) -> {
				float value = first.sampleValue(samples, x, y, z);
				return value <= 0 ? value : Math.min(value, second.sampleValue(samples, x, y, z));
			};
		}

		@Override
		public DensityFunction like() {
			return new BinaryFunction(BinaryFunction.Type.MIN, this.first, this.second);
		}
	}

	/** Works out only as much of the noise as it takes to know that it does not lift the value above zero. */
	private record QuickSum(DensityFunction value, TerrainNoise noise) implements LandFunction {
		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			DensitySampler value = this.value.compileSampler(context);
			TerrainLayers noise = this.noise.layers(context);
			return (PointSampler) (samples, x, y, z) -> noise.add(value.sampleValue(samples, x, y, z), 0, x, y, z);
		}

		@Override
		public DensityFunction like() {
			return new BinaryFunction(BinaryFunction.Type.ADD, this.value, this.noise);
		}
	}

	/** The terrain noise. Without its finest layers the ground changes by a fraction of a block. */
	private record TerrainNoise(BlendedNoise noise, int leftOut) implements LandFunction {
		TerrainLayers layers(DensityFunction.CompileContext context) {
			BlendedNoise.FbmSet layers = this.noise.createFbmSet(context.createRandom(BlendedNoise.NOISE_SEED));
			double wide = 684.412 * this.noise.xzScale();
			double tall = 684.412 * this.noise.yScale();
			return new TerrainLayers(NoiseLayers.of(layers.minLimitNoise(), 16, this.leftOut, 0.99998474F, wide, tall), NoiseLayers.of(layers.maxLimitNoise(), 16, this.leftOut, 0.99998474F, wide, tall),
					NoiseLayers.of(layers.mainNoise(), 8, Math.max(0, this.leftOut - 8), 12.75, wide / this.noise.xzFactor(), tall / this.noise.yFactor()));
		}

		@Override
		public DensitySampler compileSampler(DensityFunction.CompileContext context) {
			TerrainLayers layers = this.layers(context);
			return (PointSampler) (samples, x, y, z) -> layers.add(0, Float.NEGATIVE_INFINITY, x, y, z);
		}

		@Override
		public DensityFunction like() {
			return this.noise;
		}
	}

	/** Two noises, and a third that chooses between them. Most places get one of the two and not a mixture. */
	private record TerrainLayers(NoiseLayers low, NoiseLayers high, NoiseLayers choice) {
		/** A start value plus the noise, or something below the limit as soon as the result is sure to be there. */
		float add(float start, float lowest, int x, int y, int z) {
			if (start + this.low.all() <= lowest) {
				return start;
			}

			float share = this.choice.add(0.5F, 0, 1, x, y, z);
			if (share <= 0) {
				return this.low.add(start, lowest, Float.POSITIVE_INFINITY, x, y, z);
			}

			if (share >= 1) {
				return this.high.add(start, lowest, Float.POSITIVE_INFINITY, x, y, z);
			}

			return Mth.lerp(share, this.low.add(start, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, x, y, z), this.high.add(start, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, x, y, z));
		}
	}

	/** Far land asks for single points only. */
	@FunctionalInterface
	private interface PointSampler extends DensitySampler {
		@Override
		default void sampleVolume(SamplerContext context, DensityBuffer output, DensityVolume volume) {
			throw new UnsupportedOperationException("Far land asks for single points only");
		}
	}
}
