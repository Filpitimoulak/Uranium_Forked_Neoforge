package dev.uranium.mixin.generation.biome_borders;

import dev.uranium.compat.StandsInFor;
import dev.uranium.generation.biome.BiomeBorders;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.CachedChunkBiomeResolver;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor("net.minecraft.world.level.biome.CachedChunkBiomeResolver.*")
@Mixin(CachedChunkBiomeResolver.class)
abstract class CachedChunkBiomeResolverMixin {
	@Shadow
	@Final
	private Holder<Biome>[] noiseBiomes;
	@Shadow
	@Final
	private double[] fiddle;
	@Shadow
	@Final
	private int ySize;
	@Shadow
	@Final
	private int minQuartX;
	@Shadow
	@Final
	private int minQuartY;
	@Shadow
	@Final
	private int minQuartZ;
	@Unique
	private BiomeBorders uranium$borders;

	@Inject(method = "fill", at = @At("HEAD"), cancellable = true)
	private void uranium$fill(NoiseBiomeResolver resolver, long seed, CallbackInfo ci) {
		int index = 0;
		for (int x = 0; x < 6; x++) {
			for (int z = 0; z < 6; z++) {
				for (int y = 0; y < this.ySize; y++) {
					this.noiseBiomes[index++] = resolver.getNoiseBiome(this.minQuartX + x, this.minQuartY + y, this.minQuartZ + z);
				}
			}
		}

		this.uranium$borders = new BiomeBorders(this.noiseBiomes, this.fiddle, this.ySize, this.minQuartX, this.minQuartY, this.minQuartZ, seed);
		ci.cancel();
	}

	@Inject(method = "fillUpscaledBiomes", at = @At("HEAD"), cancellable = true)
	private void uranium$fillSection(PalettedContainer<Holder<Biome>> section, int minX, int minY, int minZ, CallbackInfo ci) {
		this.uranium$borders.fill(section, QuartPos.fromBlock(minY) - this.minQuartY - 1);
		ci.cancel();
	}

	/** For anyone who asks for a single block. */
	@Inject(method = "getFiddledDistance", at = @At("HEAD"))
	private void uranium$prepare(int point, double x, double y, double z, CallbackInfoReturnable<Double> cir) {
		this.uranium$borders.prepare(point);
	}
}
