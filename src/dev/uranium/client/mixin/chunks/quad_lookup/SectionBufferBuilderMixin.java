package dev.uranium.client.mixin.chunks.quad_lookup;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import dev.uranium.client.mesh.QuadIndex;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionBufferBuilder.class)
abstract class SectionBufferBuilderMixin {
	@Unique
	private final QuadIndex uranium$seen = new QuadIndex();

	/** Fabric API adds a second method of this name, so this one needs its full signature. */
	@WrapMethod(method = "getOrRegisterBakedQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;)I")
	private int uranium$checkSameObjectFirst(BakedQuad quad, Operation<Integer> original) {
		int index = this.uranium$seen.get(quad);
		if (index < 0) {
			index = original.call(quad);
			this.uranium$seen.put(quad, index);
		}

		return index;
	}
}
