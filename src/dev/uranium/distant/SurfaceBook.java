package dev.uranium.distant;

import dev.uranium.generation.surface.SurfaceProbe;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.jspecify.annotations.Nullable;

/**
 * The game's rules for the surface, with a page for each biome. Most rules ask for the biome first, so a page has only a few of them
 * left. They are the same for all land, so a thread keeps its book and never has to write it again.
 */
final class SurfaceBook {
	/** Far away from all land, because the game would look up values for places in here. */
	private static final DensityVolume NOWHERE = new DensityVolume(1, 1, 1, 1 << 30, 0, 1 << 30, 1, 1, 1);

	private static final class Page {
		private final SurfaceProbe rules;
		/** The last column that it was used for. */
		private int column;

		Page(SurfaceProbe rules) {
			this.rules = rules;
		}
	}

	private final RandomState state;
	private final MaterialRule rule;
	private final DensitySamplerSet samplers;
	private final Map<Holder<Biome>, Page> pages = new IdentityHashMap<>();
	private @Nullable Holder<Biome> biome;
	private Page page;
	private int column;
	private int x;
	private int z;
	private int slopeX;
	private int slopeZ;
	private int depth;
	private float guess;

	SurfaceBook(RandomState state, MaterialRule rule) {
		this.state = state;
		this.rule = rule;
		SamplerContext context = SamplerContext.EMPTY_UNCACHED;
		DensitySamplerSet game = state.samplersWithContext(context);
		DensityFunction surface = state.materialSystem().preliminarySurfaceFunction();
		DensitySampler.Bound guess = new DensitySampler() {
			@Override
			public void sampleVolume(SamplerContext samples, DensityBuffer output, DensityVolume volume) {
				for (int i = 0; i < volume.size(); i++) {
					output.set(i, SurfaceBook.this.guess);
				}
			}

			@Override
			public float sampleValue(SamplerContext samples, int x, int y, int z) {
				return SurfaceBook.this.guess;
			}
		}.bind(context);
		this.samplers = function -> function == surface ? guess : game.get(function);
	}

	/**
	 * Goes to a column.
	 *
	 * @param slopeX how much higher the ground is one block east than one block west, the same for south and north
	 * @param depth  how deep the soil is, by the game's noise
	 * @param guess  the game's rough estimate of the surface
	 */
	void column(int x, int z, int slopeX, int slopeZ, int depth, float guess) {
		this.column++;
		this.x = x;
		this.z = z;
		this.slopeX = slopeX;
		this.slopeZ = slopeZ;
		this.depth = depth;
		this.guess = guess;
	}

	/** The block at a height of the column, or null if the rules leave it as it is. See {@link SurfaceProbe#block}. */
	@Nullable BlockState block(Holder<Biome> biome, int y, int above, int below, int water) {
		if (biome != this.biome) {
			this.biome = biome;
			this.page = this.pages.computeIfAbsent(biome, this::write);
		}

		Page page = this.page;
		if (page.column != this.column) {
			page.column = this.column;
			page.rules.column(this.x, this.z, this.slopeX, this.slopeZ, this.depth);
		}

		return page.rules.block(y, above, below, water);
	}

	private Page write(Holder<Biome> biome) {
		return new Page(new SurfaceProbe(this.rule, new MaterialRuleContext(this.state.materialSystem(), this.state, NOWHERE, this.samplers, (x, y, z) -> biome, Set.of(biome))));
	}
}
