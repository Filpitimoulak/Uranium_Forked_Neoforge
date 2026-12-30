package dev.uranium.client.menu.draw;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.uranium.Uranium;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

/**
 * Tells the graphics card how to put the menus on the screen. Colors arrive already multiplied by their alpha. That way ordinary
 * things and light, which only adds, can be mixed in one draw.
 */
public final class MenuPipeline {
	public static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(Uranium.ID, "pipeline/menu"))
			.withVertexShader("core/position_tex_color")
			.withFragmentShader(Identifier.fromNamespaceAndPath(Uranium.ID, "core/menu"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
			.build();
	static final GuiPipeline GUI = GuiPipeline.of(() -> PIPELINE);

	private MenuPipeline() {
	}

	/** Compiles the shader if that has not happened yet. False if this graphics card or driver does not take it. */
	public static boolean works() {
		return RenderSystem.getCompiledPipelineNullable(PIPELINE, RenderPassLayouts.COLOR_ONLY.subpass(0)) != null;
	}
}
