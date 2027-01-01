package dev.uranium.client.mixin.entities.items;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.uranium.client.loader.ClientNeoforgeSpecific;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.client.vertex.WholeFace;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;

/** Blocks that are drawn like mobs: falling ones, those that a piston moves, and the ones in minecarts. */
@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin implements VertexConsumer {
	@Override
	public void putBakedQuad(PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
		DirectVertices target = (DirectVertices) this;
		if (!ClientNeoforgeSpecific.isPlain(quad)) {
			VertexConsumer.super.putBakedQuad(pose, quad, instance);
		} else if (target.uranium$accepts(DefaultVertexFormat.ENTITY)) {
			WholeFace.writeForEntity(target, pose, quad, instance);
		} else if (target.uranium$accepts(DefaultVertexFormat.BLOCK)) {
			WholeFace.writeForBlock(target, pose, quad, instance);
		} else {
			VertexConsumer.super.putBakedQuad(pose, quad, instance);
		}
	}
}
