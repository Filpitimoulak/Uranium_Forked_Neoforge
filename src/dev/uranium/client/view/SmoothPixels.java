package dev.uranium.client.view;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.uranium.client.menu.draw.MenuPipeline;
import dev.uranium.Uranium;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

/**
 * Draws letters at sizes in between. A pixel of the screen that lies on the border between two pixels of a letter gets a mix of both,
 * so all strokes look equally wide. Everywhere else nothing is blurred.
 */
public final class SmoothPixels {
	private static final Map<RenderPipeline, RenderPipeline> SMOOTH = new IdentityHashMap<>();

	static {
		SMOOTH.put(GuiPipeline.TEXT.pipeline(), pipeline("text", BlendFunction.TRANSLUCENT, "core/text", "TEXT"));
		SMOOTH.put(GuiPipeline.TEXT_GRAYSCALE.pipeline(), pipeline("text_grayscale", BlendFunction.TRANSLUCENT, "core/text", "TEXT", "IS_GRAYSCALE"));
		SMOOTH.put(MenuPipeline.PIPELINE, pipeline("menu", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, "core/position_tex_color"));
	}

	private SmoothPixels() {
	}

	private static RenderPipeline pipeline(String name, BlendFunction blend, String vertexShader, String... defines) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(Uranium.ID, "pipeline/smooth_" + name))
				.withVertexShader(vertexShader)
				.withFragmentShader(Identifier.fromNamespaceAndPath(Uranium.ID, "core/smooth_pixels"))
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(new ColorTargetState(blend));
		for (String define : defines) {
			builder.withShaderDefine(define);
		}

		return builder.build();
	}

	/** The same one if there is nothing to smooth, or if the graphics card does not take ours. */
	public static RenderPipeline of(RenderPipeline pipeline) {
		RenderPipeline smooth = SMOOTH.get(pipeline);
		return smooth != null && RenderSystem.getCompiledPipelineNullable(smooth, RenderPassLayouts.COLOR_ONLY.subpass(0)) != null ? smooth : pipeline;
	}
}
