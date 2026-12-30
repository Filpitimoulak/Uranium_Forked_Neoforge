package dev.uranium.client.distant;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout.Subpass;
import dev.uranium.distant.Shapes;
import dev.uranium.distant.Sprouts;
import dev.uranium.mixin.UraniumMixinPlugin;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

final class LandPipelines {
   private static final LandPipelines.Kind[] KINDS = LandPipelines.Kind.values();
   private static final BindGroupLayout LAND = BindGroupLayout.builder()
      .withUniform("LandInfo", UniformType.UNIFORM_BUFFER)
      .withUniform("LandQuads", UniformType.TEXEL_BUFFER, GpuFormat.RG32_UINT)
      .withUniform("LandPlaces", UniformType.TEXEL_BUFFER, GpuFormat.RG32_SINT)
      .withUniform("LandPaints", UniformType.TEXEL_BUFFER, GpuFormat.RG32_UINT)
      .build();
   private static final BindGroupLayout REAL = BindGroupLayout.builder().withUniform("LandReal", UniformType.TEXEL_BUFFER, GpuFormat.R32_UINT).build();
   // Without them the shader doesn't have the code at all.
   private static final boolean WAVES = UraniumMixinPlugin.states().choices().get("distant.waves", true);
   private static final boolean PLANTS = Sprouts.ON;
   private static final boolean PACKED = UraniumMixinPlugin.states().isOn("distant.packed_corners");
   private static final RenderPipeline[] ALL = new RenderPipeline[3 * KINDS.length];

   private LandPipelines() {
   }

   private static RenderPipeline create(LandPipelines.Kind kind, boolean skyInFog, boolean cloudsInFog) {
      String name = "pipeline/distant_land" + switch (kind) {
         case PLAIN -> "";
         case HOLE -> "_hole";
         case FAR -> "_far";
         case WATER -> "_water";
         case WATER_HOLE -> "_water_hole";
      } + (skyInFog ? "_sky" : "") + (cloudsInFog ? "_clouds" : "");
      Builder builder = RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("uranium", name))
         .withVertexShader(Identifier.fromNamespaceAndPath("uranium", "core/distant_land"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("uranium", "core/distant_land"))
         .withBindGroupLayout(BindGroupLayouts.GLOBALS)
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(BindGroupLayouts.FOG)
         .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
         .withBindGroupLayout(LAND)
         .withShaderDefine("PAGE", 128)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withDepthStencilState(DepthStencilState.DEFAULT)
         .withColorTargetState(
            kind != LandPipelines.Kind.WATER && kind != LandPipelines.Kind.WATER_HOLE
               ? ColorTargetState.DEFAULT
               : new ColorTargetState(BlendFunction.TRANSLUCENT)
         );
      if (kind == LandPipelines.Kind.WATER || kind == LandPipelines.Kind.WATER_HOLE) {
         builder.withShaderDefine("CLEAR_WATER");
      }

      // Water that nobody can look through is drawn with the land. Where a block is as small as a pixel there are no waves.
      if (WAVES && kind != LandPipelines.Kind.FAR) {
         builder.withShaderDefine("WAVES");
      }

      if (PLANTS) {
         builder.withShaderDefine("PLANTS");
      }

      if (PACKED) {
         builder.withShaderDefine("PACKED");
      }

      if (Shapes.DRAWN) {
         builder.withShaderDefine("SHAPES");
      }

      if (kind == LandPipelines.Kind.HOLE || kind == LandPipelines.Kind.WATER_HOLE) {
         builder.withShaderDefine("HOLE").withBindGroupLayout(REAL);
      } else if (kind == LandPipelines.Kind.FAR) {
         builder.withShaderDefine("FAR_LAND");
      }

      if (skyInFog) {
         builder.withShaderDefine("SKY_IN_FOG").withBindGroupLayout(BindGroupLayouts.SKY_SAMPLER);
      }

      if (cloudsInFog) {
         builder.withShaderDefine("CLOUDS_IN_FOG").withBindGroupLayout(BindGroupLayouts.CLOUDS_SAMPLER);
      }

      return builder.build();
   }

   static CompiledRenderPipeline get(LandPipelines.Kind kind, boolean skyInFog, boolean cloudsInFog, Subpass subpass) {
      return RenderSystem.getCompiledPipelineNullable(ALL[kind.ordinal() + KINDS.length * (cloudsInFog ? 2 : (skyInFog ? 1 : 0))], subpass);
   }

   static {
      for (int i = 0; i < ALL.length; i++) {
         int fog = i / KINDS.length;
         ALL[i] = create(KINDS[i % KINDS.length], fog > 0, fog > 1);
      }
   }

   enum Kind {
      PLAIN,
      HOLE,
      FAR,
      WATER,
      WATER_HOLE;

      static Kind water(boolean hole) {
         return hole ? WATER_HOLE : WATER;
      }
   }
}
