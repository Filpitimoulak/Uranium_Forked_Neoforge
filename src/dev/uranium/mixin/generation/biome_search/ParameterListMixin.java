package dev.uranium.mixin.generation.biome_search;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.compat.StandsInFor;
import dev.uranium.generation.biome.ClimateTree;
import java.util.List;
import net.minecraft.world.level.biome.Climate;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor({
		"net.minecraft.world.level.biome.Climate$ParameterList.findValueIndex",
		"net.minecraft.world.level.biome.Climate$RTree.search"
})
@Mixin(Climate.ParameterList.class)
abstract class ParameterListMixin<T> {
	@Shadow
	@Final
	private Climate.RTree<T> index;
	@Unique
	private @Nullable ClimateTree<T> uranium$tree;

	@Inject(method = "<init>(Ljava/util/List;I)V", at = @At("TAIL"))
	private void uranium$makeTree(List<?> values, int childrenPerNode, CallbackInfo ci) {
		this.uranium$tree = ClimateTree.of(this.index);
	}

	@WrapOperation(method = "findValueIndex(Lnet/minecraft/world/level/biome/Climate$TargetPoint;)Ljava/lang/Object;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Climate$ParameterList;findValueIndex(Lnet/minecraft/world/level/biome/Climate$TargetPoint;Lnet/minecraft/world/level/biome/Climate$DistanceMetric;)Ljava/lang/Object;"))
	private Object uranium$find(Climate.ParameterList<T> list, Climate.TargetPoint target, Climate.DistanceMetric<T> metric, Operation<Object> original) {
		ClimateTree<T> tree = this.uranium$tree;
		return tree != null && ClimateTree.canFind(target) ? tree.find(target) : original.call(list, target, metric);
	}
}
