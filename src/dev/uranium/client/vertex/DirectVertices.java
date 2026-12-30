package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteOrder;
import org.jspecify.annotations.Nullable;

/** Added to vanilla's buffer builder so several finished vertices can be written in one go. */
public interface DirectVertices {
	boolean SUPPORTED = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

	/** Whether whole vertices of this format may be written straight to memory. */
	boolean uranium$accepts(VertexFormat format);

	/** Makes room for {@code count} vertices and returns the address of the first. All of them must be written. */
	long uranium$reserve(int count);

	/** Where model boxes are noted down to be written later, or null if they have to be written at once. */
	@Nullable LateModels uranium$late();

	void uranium$setLate(LateModels late);

	/** The same rounding vanilla uses for normals: three signed bytes. */
	static int packNormal(float x, float y, float z) {
		return packAxis(x) | packAxis(y) << 8 | packAxis(z) << 16;
	}

	private static int packAxis(float value) {
		return (int) (Math.clamp(value, -1.0F, 1.0F) * 127.0F) & 0xFF;
	}
}
