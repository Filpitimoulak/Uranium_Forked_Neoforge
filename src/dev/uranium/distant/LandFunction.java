package dev.uranium.distant;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;

/** A formula of far land that stands in for one of the game's. It is made for one thread and thrown away with it. */
interface LandFunction extends DensityFunction {
	/** The formula of the game that it stands in for. */
	DensityFunction like();

	@Override
	default Interval range() {
		return this.like().range();
	}

	@Override
	default int domainAxes() {
		return this.like().domainAxes();
	}

	/** The rewriting is done by the time that there is one of these. */
	@Override
	default DensityFunction rewriteChildren(DfRewriteRule rule) {
		return this;
	}

	@Override
	default MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("Far land is never saved");
	}

	@Override
	default String getDebugName() {
		return "far land";
	}
}
