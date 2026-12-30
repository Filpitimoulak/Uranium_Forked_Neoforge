package dev.uranium.mixin.world.solid_mobs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.compat.StandsInFor;
import dev.uranium.world.SolidMobs;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor({
		"net.minecraft.world.entity.Entity.canBeCollidedWith",
		"net.minecraft.world.entity.Entity.canCollideWith",
		"net.minecraft.world.level.Level.getEntities"
})
@Mixin(EntityGetter.class)
interface EntityGetterMixin {
	@WrapOperation(method = "getEntityCollisions", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/EntityGetter;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<Entity> uranium$onlyAskThoseWhoMight(EntityGetter level, Entity source, AABB box, Predicate<? super Entity> inTheWay, Operation<List<Entity>> original) {
		List<Entity> found = SolidMobs.find(level, source, box, inTheWay);
		return found != null ? found : original.call(level, source, box, inTheWay);
	}
}
