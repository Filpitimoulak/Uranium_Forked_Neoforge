package dev.uranium.client.mixin.entities.late_models;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.vertex.CubeVertices;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.compat.StandsInFor;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.UvMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelPart.class)
@StandsInFor(value = "net.minecraft.client.model.geom.ModelPart$Cube.compile", middleOf = "net.minecraft.client.model.geom.ModelPart.compile")
abstract class ModelPartMixin {
	/** Boxes that are noted down don't have to be gone through. */
	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
	private Iterator<ModelPart.Cube> uranium$noteDown(List<ModelPart.Cube> cubes, Operation<Iterator<ModelPart.Cube>> original, PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
		UvMapping mapping = null;
		VertexConsumer target = builder;
		if (builder instanceof SpriteCoordinateExpander onSprite) {
			mapping = onSprite.mapping();
			target = onSprite.delegate();
		}

		if (target instanceof DirectVertices direct && direct.uranium$late() != null && direct.uranium$accepts(DefaultVertexFormat.ENTITY) && CubeVertices.haveAll(cubes)) {
			direct.uranium$late().add(cubes, pose, direct, mapping, light, overlay, color);
			return Collections.emptyIterator();
		}

		return original.call(cubes);
	}
}
