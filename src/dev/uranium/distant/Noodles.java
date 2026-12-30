package dev.uranium.distant;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.UnaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import org.jspecify.annotations.Nullable;

/**
 * Thin tunnels. The game goes in straight lines between the samples of several noises, and only then puts them together, block by
 * block. A tunnel can lie between samples that know nothing of it. So this first finds out for a whole cell between eight samples
 * whether there can be one at all, which is hardly ever the case.
 */
final class Noodles {
	/** Gives the eight samples around a cell. They are only worked out when somebody asks. */
	interface Samples {
		float[] corners(int input);
	}

	/** A part of the formula. */
	private abstract static class Part {
		/** The smallest and largest value in the cell, after {@link #look}. */
		float low;
		float high;

		abstract void look(Samples samples);

		abstract float at(float x, float y, float z);
	}

	private static final class Fixed extends Part {
		Fixed(float value) {
			this.low = value;
			this.high = value;
		}

		@Override
		void look(Samples samples) {
		}

		@Override
		float at(float x, float y, float z) {
			return this.low;
		}
	}

	/** A noise with straight lines between its samples. */
	private static final class Smooth extends Part {
		private final int input;
		private float[] corners;

		Smooth(int input) {
			this.input = input;
		}

		@Override
		void look(Samples samples) {
			this.corners = samples.corners(this.input);
			this.low = Float.MAX_VALUE;
			this.high = -Float.MAX_VALUE;
			for (float corner : this.corners) {
				this.low = Math.min(this.low, corner);
				this.high = Math.max(this.high, corner);
			}
		}

		@Override
		float at(float x, float y, float z) {
			float below = LandLattice.between(this.corners, 0, x, z);
			return below + (LandLattice.between(this.corners, 4, x, z) - below) * y;
		}
	}

	private static final class Absolute extends Part {
		private final Part input;

		Absolute(Part input) {
			this.input = input;
		}

		@Override
		void look(Samples samples) {
			this.input.look(samples);
			this.low = Math.max(0, Math.max(this.input.low, -this.input.high));
			this.high = Math.max(-this.input.low, this.input.high);
		}

		@Override
		float at(float x, float y, float z) {
			return Math.abs(this.input.at(x, y, z));
		}
	}

	private static final class Both extends Part {
		private final BinaryFunction.Type type;
		private final Part left;
		private final Part right;

		Both(BinaryFunction.Type type, Part left, Part right) {
			this.type = type;
			this.left = left;
			this.right = right;
		}

		@Override
		void look(Samples samples) {
			this.left.look(samples);
			this.right.look(samples);
			if (this.type == BinaryFunction.Type.MUL) {
				float a = this.left.low * this.right.low;
				float b = this.left.low * this.right.high;
				float c = this.left.high * this.right.low;
				float d = this.left.high * this.right.high;
				this.low = Math.min(Math.min(a, b), Math.min(c, d));
				this.high = Math.max(Math.max(a, b), Math.max(c, d));
			} else {
				this.low = this.join(this.left.low, this.right.low);
				this.high = this.join(this.left.high, this.right.high);
			}
		}

		private float join(float a, float b) {
			return switch (this.type) {
				case ADD -> a + b;
				case MUL -> a * b;
				case MIN -> Math.min(a, b);
				default -> Math.max(a, b);
			};
		}

		@Override
		float at(float x, float y, float z) {
			return this.join(this.left.at(x, y, z), this.right.at(x, y, z));
		}
	}

	private static final class Choice extends Part {
		private final Part input;
		private final float from;
		private final float to;
		private final Part inside;
		private final Part outside;

		Choice(Part input, float from, float to, Part inside, Part outside) {
			this.input = input;
			this.from = from;
			this.to = to;
			this.inside = inside;
			this.outside = outside;
		}

		@Override
		void look(Samples samples) {
			this.input.look(samples);
			this.low = Float.MAX_VALUE;
			this.high = -Float.MAX_VALUE;
			if (this.input.high >= this.from && this.input.low < this.to) {
				this.add(this.inside, samples);
			}

			if (this.input.low < this.from || this.input.high >= this.to) {
				this.add(this.outside, samples);
			}
		}

		private void add(Part part, Samples samples) {
			part.look(samples);
			this.low = Math.min(this.low, part.low);
			this.high = Math.max(this.high, part.high);
		}

		@Override
		float at(float x, float y, float z) {
			float value = this.input.at(x, y, z);
			return (value >= this.from && value < this.to ? this.inside : this.outside).at(x, y, z);
		}
	}

	private final DensityFunction function;
	private final List<UpscaleFunction> noises = new ArrayList<>();
	private final Part formula;

	private Noodles(DensityFunction function) {
		this.function = function;
		this.formula = this.read(function);
	}

	/** Null if this formula has something in it that nobody expects there. */
	static @Nullable Noodles of(DensityFunction function) {
		try {
			return new Noodles(function);
		} catch (UnsupportedOperationException e) {
			return null;
		}
	}

	/** The whole formula, as the game has it. */
	DensityFunction function() {
		return this.function;
	}

	/** The parts of it that have straight lines between samples. */
	List<UpscaleFunction> noises() {
		return this.noises;
	}

	/** What has to be sampled. */
	List<DensityFunction> inputs() {
		return this.noises.stream().map(UpscaleFunction::input).toList();
	}

	private Part read(DensityFunction original) {
		DensityFunction function = DfRewriteRule.INLINE_REFERENCE.rewrite(original);
		if (function != original) {
			return this.read(function);
		}

		return switch (function) {
			case ConstantFunction constant -> new Fixed(constant.value());
			case UpscaleFunction upscale when LandLattice.isOurs(upscale) -> {
				int known = this.noises.indexOf(upscale);
				if (known < 0) {
					known = this.noises.size();
					this.noises.add(upscale);
				}

				yield new Smooth(known);
			}
			case UnaryFunction(UnaryFunction.Type type, DensityFunction input) when type == UnaryFunction.Type.ABS -> new Absolute(this.read(input));
			case BinaryFunction(BinaryFunction.Type type, DensityFunction left, DensityFunction right)
					when type == BinaryFunction.Type.ADD || type == BinaryFunction.Type.MUL || type == BinaryFunction.Type.MIN || type == BinaryFunction.Type.MAX -> new Both(type, this.read(left), this.read(right));
			case RangeChoiceFunction(DensityFunction input, float min, float max, DensityFunction inside, DensityFunction outside) -> new Choice(this.read(input), min, max, this.read(inside), this.read(outside));
			default -> throw new UnsupportedOperationException(function.toString());
		};
	}

	/** Whether there may be a tunnel somewhere in this cell. After this, {@link #isSolid} is about the same one. */
	boolean isIn(Samples samples) {
		this.formula.look(samples);
		return this.formula.low <= 0;
	}

	/** The place inside of the cell, each from 0 to 1. */
	boolean isSolid(float x, float y, float z) {
		return this.formula.at(x, y, z) > 0;
	}
}
