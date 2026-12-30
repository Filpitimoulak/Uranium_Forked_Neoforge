package dev.uranium.client.mesh;

import org.jspecify.annotations.Nullable;

/** Added to vanilla's copy of the world around a section. */
public interface SnapshotRegion {
	@Nullable MeshSnapshot uranium$snapshot();

	void uranium$setSnapshot(@Nullable MeshSnapshot snapshot);
}
