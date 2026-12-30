package dev.uranium.client.mixin.particles.open_air;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.particle.OpenAir;
import dev.uranium.compat.StandsInFor;
import java.util.List;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor({
		"net.minecraft.world.entity.Entity.collideBoundingBox",
		"net.minecraft.world.entity.Entity.collectCollidersIgnoringWorldBorder",
		"net.minecraft.world.entity.Entity.collideWithShapes",
		"net.minecraft.world.level.CollisionGetter.getBlockCollisionsFromContext",
		"net.minecraft.world.level.BlockCollisions.computeNext",
		"net.minecraft.world.level.chunk.LevelChunk.getBlockState"
})
@Mixin(Particle.class)
abstract class ParticleMixin {
	@WrapOperation(
			method = "move",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;collideBoundingBox(Lnet/minecraft/world/phys/shapes/CollisionContext;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;")
	)
	private Vec3 uranium$nothingInTheWay(CollisionContext context, Vec3 movement, AABB box, Level level, List<VoxelShape> others, Operation<Vec3> original) {
		boolean free = others.isEmpty() && OpenAir.isAround(level, box, movement);
		return free ? movement : original.call(context, movement, box, level, others);
	}
}
