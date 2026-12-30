package dev.uranium.generation.sky;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/** Outside of this box the buildings around a new chunk don't change its ground. */
public interface ReachOfBuildings {
   @Nullable BoundingBox uranium$affectedBox();
}
