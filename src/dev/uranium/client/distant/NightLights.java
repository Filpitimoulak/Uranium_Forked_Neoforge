package dev.uranium.client.distant;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.uranium.Uranium;
import dev.uranium.distant.Lamps;
import dev.uranium.distant.LandView;
import dev.uranium.mixin.UraniumMixinPlugin;
import java.io.IOException;
import java.nio.IntBuffer;
import java.util.List;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/** Night Lights: each lamp of far buildings is a small bright spot that never gets smaller than the card can draw calmly, only dimmer. By day there are none. */
public final class NightLights implements AutoCloseable {
   private static final int MOST = 16384;
   private static final int INTS = 4;
   private static final RenderPipeline PIPELINE = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("uranium", "pipeline/night_lights"))
      .withVertexShader(Identifier.fromNamespaceAndPath("uranium", "core/night_lights"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("uranium", "core/night_lights"))
      .withBindGroupLayout(BindGroupLayouts.GLOBALS)
      .withBindGroupLayout(BindGroupLayouts.FOG)
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("LandInfo", UniformType.UNIFORM_BUFFER)
            .withUniform("Lamps", UniformType.TEXEL_BUFFER, GpuFormat.RG32_SINT)
            .withUniform("LandReal", UniformType.TEXEL_BUFFER, GpuFormat.R32_UINT)
            .build()
      )
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
      .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
      .withCull(false)
      .build();
   private static boolean broken;
   private @Nullable GpuBuffer lamps;
   private int count;
   private long version = -1L;

   public static void turn(boolean on) {
      if (on != Lamps.isOn()) {
         Lamps.use(on);
         DistantLand.lampsChanged();

         try {
            UraniumMixinPlugin.states().choices().set(Lamps.NAME, on, Lamps.USUALLY_ON);
         } catch (IOException e) {
            Uranium.LOGGER.error("Could not save the choice for the lights of distant land", e);
         }
      }
   }

   /** Before the pass. Only does something after the chosen pieces have changed. */
   void update(List<LandPiece> chosen, long version) {
      if (!Lamps.isOn() || version == this.version || broken) {
         return;
      }

      this.version = version;
      int count = 0;

      for (LandPiece piece : chosen) {
         count += piece.shape.lamps().length;
      }

      this.count = Math.min(count, MOST);
      if (count == 0) {
         return;
      }

      if (this.lamps == null) {
         this.lamps = RenderSystem.getDevice().createBuffer(() -> "Lamps of distant land", 264, MOST * INTS * 4L);
      }

      IntBuffer data = MemoryUtil.memAllocInt(this.count * INTS);

      try {
         for (LandPiece piece : chosen) {
            int level = LandView.level(piece.key);
            int x = LandView.tileX(piece.key) * 32 << level;
            int z = LandView.tileZ(piece.key) * 32 << level;

            for (long lamp : piece.shape.lamps()) {
               if (data.hasRemaining()) {
                  data.put(x + Lamps.x(lamp)).put(z + Lamps.z(lamp)).put(Lamps.y(lamp)).put(Lamps.light(lamp) | Lamps.color(lamp) << 4 | Lamps.shape(lamp) << 8 | level << 12);
               }
            }
         }

         data.flip();
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.lamps.slice(0L, data.remaining() * 4L), MemoryUtil.memByteBuffer(data));
      } finally {
         MemoryUtil.memFree(data);
      }
   }

   boolean isEmpty() {
      return !Lamps.isOn() || this.count == 0 || this.lamps == null || broken;
   }

   int count() {
      return this.isEmpty() ? 0 : this.count;
   }

   /** Whether the pipeline is there. The caller sets everything else that far land uses, too. */
   boolean bind(RenderPass pass) {
      CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(PIPELINE, pass.activeSubpass());
      if (pipeline == null) {
         broken = true;
         Uranium.LOGGER.error("This graphics card does not take the shader for the lights of distant land. They stay off");
         return false;
      }

      pass.setPipeline(pipeline);
      pass.setUniform("Lamps", this.lamps);
      return true;
   }

   @Override
   public void close() {
      if (this.lamps != null) {
         this.lamps.close();
      }
   }
}
