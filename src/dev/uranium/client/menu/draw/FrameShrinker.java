package dev.uranium.client.menu.draw;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.uranium.Uranium;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.Identifier;

/** Makes a small picture of what has been drawn. The graphics card does the work, so there is little to copy and nothing waits for it. */
public final class FrameShrinker {
	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath(Uranium.ID, "pipeline/shrink"))
			.withVertexShader("core/screentriangle")
			.withFragmentShader(Identifier.fromNamespaceAndPath(Uranium.ID, "core/shrink"))
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.build();

	private FrameShrinker() {
	}

	/** @param result gets the picture a few frames later and has to close it */
	public static void shrink(RenderTarget from, int width, int height, Consumer<NativeImage> result) {
		TextureTarget small = new TextureTarget("Uranium last frame", width, height, GpuFormat.RGBA8_UNORM, null);
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Uranium last frame", RenderPassLayouts.COLOR_ONLY, small.getColorTextureView())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("InSampler", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.draw(3, 1, 0, 0);
		} catch (RuntimeException e) {
			small.destroyBuffers();
			throw e;
		}

		Screenshot.takeScreenshot(small, picture -> {
			small.destroyBuffers();
			result.accept(picture);
		});
	}
}
