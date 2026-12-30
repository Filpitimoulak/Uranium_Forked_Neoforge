package dev.uranium.client.mixin.entities.model_vertices;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.vertex.CubeVertices;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.UvMapping;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelPart.Cube.class)
@StandsInFor(middleOf = "net.minecraft.client.model.geom.ModelPart$Cube.compile")
abstract class CubeMixin implements CubeVertices.Holder {
	@Unique
	private static final ModelPart.Polygon[] uranium$NOTHING = {};

	@Shadow
	@Final
	public ModelPart.Polygon[] polygons;

	@Unique
	private @Nullable CubeVertices uranium$vertices;
	@Unique
	private int uranium$uses;

	/** Some mods swap the faces of a box, usually right after making it. So look closely at first, and now and then later on. */
	@Override
	public CubeVertices uranium$vertices() {
		int uses = this.uranium$uses++;
		if (uses < 8 || (uses & 63) == 0) {
			this.uranium$vertices = CubeVertices.of(this.uranium$vertices, this.polygons);
		}

		return this.uranium$vertices;
	}

	/** Faces that are already written don't have to be gone through. */
	@ModifyExpressionValue(method = "compile", at = @At(value = "FIELD", target = "Lnet/minecraft/client/model/geom/ModelPart$Cube;polygons:[Lnet/minecraft/client/model/geom/ModelPart$Polygon;", opcode = Opcodes.GETFIELD))
	private ModelPart.Polygon[] uranium$writeWholeCube(ModelPart.Polygon[] polygons, PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
		UvMapping mapping = null;
		VertexConsumer target = builder;
		if (builder instanceof SpriteCoordinateExpander onSprite) {
			mapping = onSprite.mapping();
			target = onSprite.delegate();
		}

		if (target instanceof DirectVertices direct && direct.uranium$accepts(DefaultVertexFormat.ENTITY) && RenderSystem.isOnRenderThread()) {
			this.uranium$vertices().write(pose, direct, mapping, light, overlay, color);
			return uranium$NOTHING;
		}

		return polygons;
	}
}
