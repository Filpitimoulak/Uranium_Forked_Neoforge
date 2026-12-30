package dev.uranium.generation.surface;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import org.jspecify.annotations.Nullable;

/** Answers which block the game's rules would put at a place in the ground, without building the ground. */
public final class SurfaceProbe {
	private final MaterialRuleContext context;
	private final Spot spot;
	private final SurfaceRule rule;

	public SurfaceProbe(MaterialRule rule, MaterialRuleContext context) {
		this.context = context;
		this.spot = new Spot(context);
		this.rule = SurfaceRule.of(rule, this.spot);
	}

	/** @param slopeX how much higher the ground is one block east than one block west, the same for south and north */
	public void column(int x, int z, int slopeX, int slopeZ) {
		this.context.updateXZ(x, z, slopeX, slopeZ);
		this.spot.column++;
	}

	/** The same if somebody already knows how deep the soil is, because the game would work it out from its noise once more. */
	public void column(int x, int z, int slopeX, int slopeZ, int surfaceDepth) {
		MaterialRuleContext context = this.context;
		context.lastUpdateXZ++;
		context.lastUpdateY++;
		context.blockX = x;
		context.blockZ = z;
		context.surfaceGradientX = slopeX;
		context.surfaceGradientZ = slopeZ;
		context.surfaceDepth = surfaceDepth;
		this.spot.column++;
	}

	/**
	 * @param groundAbove how many blocks of ground there are above this one, counting this one
	 * @param groundBelow how many there are down to the next cave, counting this one
	 * @param water       the first height above the water that covers this column, or the smallest number if it is dry
	 * @return the block, or null if the rules leave it as it is
	 */
	public @Nullable BlockState block(int y, int groundAbove, int groundBelow, int water) {
		this.context.updateY(groundAbove, groundBelow, water, y);
		Spot spot = this.spot;
		spot.y = y;
		spot.groundAbove = groundAbove;
		spot.groundBelow = groundBelow;
		spot.water = water;
		spot.lowest = Integer.MIN_VALUE;
		return this.rule.block(spot);
	}
}
