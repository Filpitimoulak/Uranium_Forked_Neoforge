package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.Nullable;

/** A piece of a model that any thread can write. All of its vertices have the format of mobs and items. */
interface LateShape {
	int VERTEX_SIZE = 36;

	int vertexCount();

	/**
	 * Writes all vertices to this address.
	 *
	 * @param extra whatever else this kind of shape needs to know
	 * @param scratch belongs to the thread
	 */
	void write(long out, PoseStack.Pose pose, @Nullable Object extra, int light, int overlay, int color, CubeVertices.Scratch scratch);

	/** How many bytes it takes. */
	default int size() {
		return this.vertexCount() * VERTEX_SIZE;
	}
}
