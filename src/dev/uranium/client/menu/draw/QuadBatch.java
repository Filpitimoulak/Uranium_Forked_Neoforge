package dev.uranium.client.menu.draw;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jspecify.annotations.Nullable;

/** Many rectangles in the order in which they were drawn. For the game they are one element, so they become one draw. */
final class QuadBatch implements GuiElementRenderState {
	/** Left and top, right and bottom, the same four in the texture, and the color. */
	private static final int INTS = 7;
	private static final float TEXTURE = 1.0F / Atlas.SIZE;

	private final ScreenRectangle screen;
	private final TextureSetup texture;
	private int[] quads = new int[512 * INTS];
	private int size;

	QuadBatch(ScreenRectangle screen, TextureSetup texture) {
		this.screen = screen;
		this.texture = texture;
	}

	private static int pack(int x, int y) {
		return x & 0xFFFF | y << 16;
	}

	/** @param color with its colors already multiplied by its alpha */
	void add(int left, int top, int right, int bottom, float u0, float v0, float u1, float v1, int color) {
		if (this.size == this.quads.length) {
			this.quads = Arrays.copyOf(this.quads, this.size * 2);
		}

		int[] quads = this.quads;
		int i = this.size;
		quads[i] = pack(left, top);
		quads[i + 1] = pack(right, bottom);
		quads[i + 2] = Float.floatToRawIntBits(u0 * TEXTURE);
		quads[i + 3] = Float.floatToRawIntBits(v0 * TEXTURE);
		quads[i + 4] = Float.floatToRawIntBits(u1 * TEXTURE);
		quads[i + 5] = Float.floatToRawIntBits(v1 * TEXTURE);
		quads[i + 6] = color;
		this.size = i + INTS;
	}

	void clear() {
		this.size = 0;
	}

	boolean isEmpty() {
		return this.size == 0;
	}

	@Override
	public void buildVertices(VertexConsumer vertices) {
		int[] quads = this.quads;
		for (int i = 0; i < this.size; i += INTS) {
			float left = (short) quads[i];
			float top = quads[i] >> 16;
			float right = (short) quads[i + 1];
			float bottom = quads[i + 1] >> 16;
			float u0 = Float.intBitsToFloat(quads[i + 2]);
			float v0 = Float.intBitsToFloat(quads[i + 3]);
			float u1 = Float.intBitsToFloat(quads[i + 4]);
			float v1 = Float.intBitsToFloat(quads[i + 5]);
			int color = quads[i + 6];
			vertices.addVertex(left, top, 0).setUv(u0, v0).setColor(color);
			vertices.addVertex(left, bottom, 0).setUv(u0, v1).setColor(color);
			vertices.addVertex(right, bottom, 0).setUv(u1, v1).setColor(color);
			vertices.addVertex(right, top, 0).setUv(u1, v0).setColor(color);
		}
	}

	@Override
	public GuiPipeline pipeline() {
		return MenuPipeline.GUI;
	}

	@Override
	public TextureSetup textureSetup() {
		return this.texture;
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return null;
	}

	@Override
	public ScreenRectangle bounds() {
		return this.screen;
	}
}
