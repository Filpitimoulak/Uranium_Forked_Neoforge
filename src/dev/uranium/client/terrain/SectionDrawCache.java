package dev.uranium.client.terrain;

import org.jspecify.annotations.Nullable;

/** Added to compiled section meshes. */
public interface SectionDrawCache {
	/** The section's draws as {@link DrawRecord} packs them, or null when its place in GPU memory changed and they must be worked out again. */
	int @Nullable [] uranium$record();

	void uranium$setRecord(int @Nullable [] record);

	/** The section that has this mesh, or null as long as none has it. */
	@Nullable Object uranium$section();

	void uranium$setSection(Object section);

	/** Any thread, before the section gets the mesh. */
	static void belongsTo(Object mesh, Object section) {
		if (mesh instanceof SectionDrawCache cache) {
			cache.uranium$setSection(section);
		}
	}

	/** Any thread, after a section got another mesh. */
	static void changed(Object section) {
		ChangeLog.MESHES.add(section);
	}

	/** Called by the render thread, for meshes as well as for other things that have a place in GPU memory. */
	static void invalidate(Object mesh) {
		if (mesh instanceof SectionDrawCache cache) {
			boolean known = cache.uranium$record() != null;
			cache.uranium$setRecord(null);
			Object section = cache.uranium$section();
			// Nobody can have drawn a mesh that belongs to no section, unless its draws were asked for some other way.
			if (section != null || known) {
				ChangeLog.MESHES.add(section);
			}
		}
	}
}
