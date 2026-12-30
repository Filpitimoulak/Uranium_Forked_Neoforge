package dev.uranium.client.vertex;

import net.minecraft.util.ARGB;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/** Writes the four corners of a particle in one go, with vanilla's maths. Render thread only. */
public final class ParticleVertices {
	private static final int VERTEX_SIZE = 28;
	private static final Quaternionf ROTATION = new Quaternionf();
	private static final Vector3f CORNER = new Vector3f();

	private ParticleVertices() {
	}

	public static void write(DirectVertices target, float x, float y, float z, float xRot, float yRot, float zRot, float wRot, float scale,
			float u0, float u1, float v0, float v1, int color, int light) {
		ROTATION.set(xRot, yRot, zRot, wRot);
		int abgr = ARGB.toABGR(color);
		long out = target.uranium$reserve(4);
		corner(out, x, y, z, 1.0F, -1.0F, scale, u1, v1, abgr, light);
		corner(out + VERTEX_SIZE, x, y, z, 1.0F, 1.0F, scale, u1, v0, abgr, light);
		corner(out + 2 * VERTEX_SIZE, x, y, z, -1.0F, 1.0F, scale, u0, v0, abgr, light);
		corner(out + 3 * VERTEX_SIZE, x, y, z, -1.0F, -1.0F, scale, u0, v1, abgr, light);
	}

	private static void corner(long out, float x, float y, float z, float right, float up, float scale, float u, float v, int abgr, int light) {
		Vector3f position = CORNER.set(right, up, 0.0F).rotate(ROTATION).mul(scale).add(x, y, z);
		MemoryUtil.memPutFloat(out, position.x);
		MemoryUtil.memPutFloat(out + 4L, position.y);
		MemoryUtil.memPutFloat(out + 8L, position.z);
		MemoryUtil.memPutFloat(out + 12L, u);
		MemoryUtil.memPutFloat(out + 16L, v);
		MemoryUtil.memPutInt(out + 20L, abgr);
		MemoryUtil.memPutInt(out + 24L, light);
	}
}
