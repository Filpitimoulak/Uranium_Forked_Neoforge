package dev.uranium.mixin.generation.surface;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.uranium.compat.StandsInFor;
import dev.uranium.generation.surface.SurfaceColumns;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.ChunkTerrainBuilder;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@StandsInFor({
		"net.minecraft.world.level.levelgen.ChunkTerrainBuilder.fillColumn",
		"net.minecraft.world.level.levelgen.material.rule.ConditionRule.*",
		"net.minecraft.world.level.levelgen.material.rule.SequenceRule.*",
		"net.minecraft.world.level.levelgen.material.rule.BlockRule.*",
		"net.minecraft.world.level.levelgen.material.rule.OreVeinRule.*",
		"net.minecraft.world.level.levelgen.material.condition.BiomeCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.StoneDepthCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.WaterCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.YCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.NotCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.VerticalGradientCondition.*",
		"net.minecraft.world.level.levelgen.material.condition.AbovePreliminarySurfaceCondition.*"
})
@Mixin(ChunkTerrainBuilder.class)
abstract class ChunkTerrainBuilderMixin {
	@Unique
	private SurfaceColumns uranium$columns;

	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;compile(Lnet/minecraft/world/level/levelgen/material/MaterialRuleContext;)Lnet/minecraft/world/level/levelgen/material/rule/RuleEvaluator;"))
	private RuleEvaluator uranium$prepare(MaterialRule rule, MaterialRuleContext context, Operation<RuleEvaluator> original) {
		this.uranium$columns = new SurfaceColumns(rule, context);
		return new SurfaceColumns.Later(() -> original.call(rule, context));
	}

	@WrapOperation(method = "fillChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/ChunkTerrainBuilder;fillColumn(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseColumn;IILnet/minecraft/world/level/chunk/CarvingMask$Column;Lnet/minecraft/world/level/levelgen/Aquifer;)V"))
	private void uranium$fillColumn(ChunkTerrainBuilder builder, ChunkAccess chunk, NoiseColumn column, int blockX, int blockZ, CarvingMask.Column carving, Aquifer aquifer, Operation<Void> original, @Local(argsOnly = true) CarvingMask mask) {
		this.uranium$columns.fill(chunk, column, blockX, blockZ, mask, aquifer);
	}

	@Inject(method = "fillChunk", at = @At("RETURN"))
	private void uranium$finish(ChunkAccess chunk, NoiseChunk noiseChunk, @Nullable CarvingMask carving, CallbackInfo ci) {
		SurfaceColumns.finish(chunk);
	}
}
