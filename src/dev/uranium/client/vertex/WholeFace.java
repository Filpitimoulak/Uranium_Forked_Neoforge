package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/** Writes the four corners of a model face in one go, with vanilla's maths. */
public final class WholeFace {
	private static final int ENTITY_SIZE = 36;
	private static final int BLOCK_SIZE = 28;
	/** What the game starts with, and what most blocks keep. */
	private static final int FULL_BRIGHTNESS = 255;

	private WholeFace() {
	}

	public static void writeForEntity(DirectVertices target, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
		Vector3f vector = new Vector3f();
		Vector3f direction = pose.transformNormal(quad.direction().getUnitVec3f(), vector);
		int normal = DirectVertices.packNormal(direction.x, direction.y, direction.z);
		long out = target.uranium$reserve(4);
		for (int corner = 0; corner < 4; corner++, out += ENTITY_SIZE) {
			writeStart(out, pose.pose(), quad, instance, corner, vector);
			MemoryUtil.memPutInt(out + 24L, instance.overlayCoords());
			MemoryUtil.memPutInt(out + 28L, instance.getLightCoordsWithEmission(corner, quad.materialInfo().lightEmission()));
			MemoryUtil.memPutInt(out + 32L, normal);
		}
	}

	public static void writeForBlock(DirectVertices target, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
		Vector3f vector = new Vector3f();
		long out = target.uranium$reserve(4);
		for (int corner = 0; corner < 4; corner++, out += BLOCK_SIZE) {
			writeStart(out, pose.pose(), quad, instance, corner, vector);
			MemoryUtil.memPutInt(out + 24L, instance.getLightCoordsWithEmission(corner, quad.materialInfo().lightEmission()));
		}
	}

	private static void writeStart(long out, Matrix4f matrix, BakedQuad quad, QuadInstance instance, int corner, Vector3f vector) {
		Vector3f at = matrix.transformPosition(quad.position(corner), vector);
		int brightness = instance.getBrightness(corner);
		int color = brightness == FULL_BRIGHTNESS ? instance.getColor() : ARGB.scaleRGB(instance.getColor(), brightness);
		MemoryUtil.memPutFloat(out, at.x);
		MemoryUtil.memPutFloat(out + 4L, at.y);
		MemoryUtil.memPutFloat(out + 8L, at.z);
		MemoryUtil.memPutInt(out + 12L, ARGB.toABGR(color));
		MemoryUtil.memPutLong(out + 16L, quad.packedUV(corner));
	}
}
