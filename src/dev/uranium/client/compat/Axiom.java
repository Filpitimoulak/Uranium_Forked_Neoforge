package dev.uranium.client.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * While you try out a change, Axiom draws the chunk sections around it itself and hides the game's. It does so inside methods
 * that Uranium does the work of, so Uranium asks the same question there.
 */
public final class Axiom {
	private static final @Nullable MethodHandle IS_OVERRIDING = find();

	private Axiom() {
	}

	private static @Nullable MethodHandle find() {
		try {
			Class<?> overrider = Class.forName("com.moulberry.axiom.render.ChunkRenderOverrider");
			return MethodHandles.publicLookup().findStatic(overrider, "isOverridingSection", MethodType.methodType(boolean.class, int.class, int.class, int.class));
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}

	/** Whether Axiom draws this section itself at the moment. */
	public static boolean hides(RenderSection section) {
		if (IS_OVERRIDING == null) {
			return false;
		}

		BlockPos origin = section.getRenderOrigin();
		try {
			return (boolean) IS_OVERRIDING.invokeExact(origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4);
		} catch (Throwable e) {
			throw new IllegalStateException("Axiom could not say which chunk sections it draws", e);
		}
	}

	public static boolean hidesOne(Object[] sections, int count) {
		if (IS_OVERRIDING != null) {
			for (int i = 0; i < count; i++) {
				if (hides((RenderSection) sections[i])) {
					return true;
				}
			}
		}

		return false;
	}

	/** The mesh of a section, or an empty one if it is hidden. */
	public static SectionMesh meshOf(RenderSection section) {
		return hides(section) ? CompiledSectionMesh.EMPTY : section.getSectionMesh();
	}
}
