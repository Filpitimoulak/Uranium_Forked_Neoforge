package dev.uranium.client.vulkan;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;

/**
 * The shader of the ground holds both ways of reading a texture and asks at every pixel which one the options want. The answer is the same for the
 * whole picture. Here there is a shader for each answer, so the card keeps no room for the way that isn't taken.
 */
public final class OneFilter {
   private static final String NAME = "URANIUM_RGSS";
   private static final Identifier SAMPLING = Identifier.withDefaultNamespace("texture_sampling.glsl");
   private static final Map<RenderPipeline, RenderPipeline> NEAREST = new IdentityHashMap<>();
   private static final Map<RenderPipeline, RenderPipeline> RGSS = new IdentityHashMap<>();

   private OneFilter() {
   }

   /** Behind the block with the uniform of the same name: from here on the name is the answer. Without our define nothing changes. */
   public static String change(Identifier id, String source) {
      return id.equals(SAMPLING) ? source + "\n#ifdef " + NAME + "\n#define UseRgss " + NAME + "\n#endif\n" : source;
   }

   /** The answer comes from where the game takes it for the uniform. */
   public static synchronized RenderPipeline of(RenderPipeline original) {
      boolean rgss = Minecraft.getInstance().gameRenderer.gameRenderState().optionsRenderState.textureFiltering == TextureFilteringMethod.RGSS;
      return (rgss ? RGSS : NEAREST).computeIfAbsent(original, pipeline -> copy(pipeline, rgss));
   }

   private static RenderPipeline copy(RenderPipeline original, boolean rgss) {
      return new RenderPipeline(
         original.getLocation(),
         original.getShaders(),
         original.getShaderDefines().withOverrides(ShaderDefines.builder().define(NAME, rgss ? 1 : 0).build()),
         original.getBindGroupLayouts(),
         original.getColorTargetStates().toArray(ColorTargetState[]::new),
         original.getDepthStencilState(),
         original.getPolygonMode(),
         original.isCull(),
         original.getVertexFormatBindings().toArray(VertexFormat[]::new),
         original.getPrimitiveTopology(),
         original.pushConstantSize()
      ) {};
   }
}
