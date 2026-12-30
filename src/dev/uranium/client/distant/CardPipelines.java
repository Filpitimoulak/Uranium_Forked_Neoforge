package dev.uranium.client.distant;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.pipeline.ShaderSource.CachedIncludeSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout.Builder;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline.Pending;
import dev.uranium.Uranium;
import dev.uranium.client.vulkan.VulkanAccess;
import dev.uranium.distant.LandPrograms;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

final class CardPipelines {
   static final String[] TABLES = new String[]{"Hashes", "Layers", "Heights", "Origins", "Curves"};
   private static final GpuFormat[] TABLE_FORMATS = new GpuFormat[]{
      GpuFormat.RG8_UINT, GpuFormat.RGBA32_FLOAT, GpuFormat.RGBA32_FLOAT, GpuFormat.RGBA32_FLOAT, GpuFormat.RGBA32_FLOAT
   };
   /** Kept from world to world, because the programs are nearly always the same. */
   private static @Nullable CardPipelines last;
   private static boolean watched;
   private final String[] texts;
   private final RenderPassLayout[] layouts = new RenderPassLayout[CardPipelines.Step.values().length];
   private final CompletableFuture<?>[] pending = new CompletableFuture[CardPipelines.Step.values().length];
   private final @Nullable CompiledRenderPipeline[] ready = new CompiledRenderPipeline[CardPipelines.Step.values().length];
   private int done;
   private boolean broken;

   private CardPipelines(LandPrograms programs, String[] texts) {
      this.texts = texts;
      int columns = programs.columnTextures();

      for (CardPipelines.Step step : CardPipelines.Step.values()) {
         GpuFormat[] formats = formats(step, columns);
         this.layouts[step.ordinal()] = RenderPassLayout.simple("Distant land: " + name(step), formats[0], Arrays.copyOfRange(formats, 1, formats.length));
         RenderPipeline pipeline = pipeline(step, columns, formats.length);
         this.pending[step.ordinal()] = CompletableFuture.supplyAsync(
            () -> RenderSystem.getPipelineBuilder()
               .compilePipeline(pipeline, this.layouts[step.ordinal()].subpass(0), new CardPipelines.Source(texts[step.ordinal()])),
            Util.backgroundExecutor()
         );
      }
   }

   static CardPipelines of(LandPrograms programs) {
      String[] texts = new String[]{programs.columns(), programs.density(), programs.blocks(), programs.surface()};
      if (last == null || !Arrays.equals(last.texts, texts)) {
         if (last != null) {
            last.close(false);
         }

         if (!watched) {
            watched = true;
            VulkanAccess.beforeClose(CardPipelines::deviceCloses);
         }

         Uranium.LOGGER.debug("New programs for distant land");
         last = new CardPipelines(programs, texts);
      }

      return last;
   }

   private static void deviceCloses() {
      watched = false;
      if (last != null) {
         last.close(true);
         last = null;
      }
   }

   private void close(boolean atOnce) {
      for (CompiledRenderPipeline pipeline : this.ready) {
         if (pipeline != null) {
            pipeline.close();
         }
      }

      // Those that are still being compiled exist on the card, too, or will in a moment.
      for (int i = this.done; i < this.pending.length; i++) {
         if (atOnce) {
            try {
               finishAndClose(this.pending[i].join());
            } catch (RuntimeException e) {
               Uranium.LOGGER.debug("A program for distant land that nobody needs any more did not compile", e);
            }
         } else {
            this.pending[i].thenAccept(pending -> Minecraft.getInstance().execute(() -> finishAndClose(pending)));
         }
      }
   }

   private static void finishAndClose(Object pending) {
      CompiledRenderPipeline pipeline = ((Pending)pending).finishCompile();
      if (pipeline != null) {
         pipeline.close();
      }
   }

   private static String name(CardPipelines.Step step) {
      return step.name().toLowerCase(Locale.ROOT);
   }

   static GpuFormat[] formats(CardPipelines.Step step, int columnTextures) {
      return switch (step) {
         case COLUMNS -> {
            GpuFormat[] formats = new GpuFormat[columnTextures];
            Arrays.fill(formats, GpuFormat.RGBA32_FLOAT);
            yield formats;
         }
         case DENSITY -> new GpuFormat[]{GpuFormat.R32_FLOAT, GpuFormat.RGBA32_FLOAT};
         case BLOCKS -> new GpuFormat[]{GpuFormat.RGBA8_UNORM};
         case SURFACE -> new GpuFormat[]{GpuFormat.R32_FLOAT};
      };
   }

   private static RenderPipeline pipeline(CardPipelines.Step step, int columnTextures, int targets) {
      Builder inputs = BindGroupLayout.builder().withUniform("LandJob", UniformType.UNIFORM_BUFFER);

      for (int i = 0; i < TABLES.length; i++) {
         inputs.withUniform(TABLES[i], UniformType.TEXEL_BUFFER, TABLE_FORMATS[i]);
      }

      if (step == CardPipelines.Step.DENSITY) {
         for (int i = 0; i < columnTextures; i++) {
            inputs.withUniform("Columns" + i, UniformType.COMBINED_IMAGE_SAMPLER);
         }
      } else if (step != CardPipelines.Step.COLUMNS) {
         inputs.withUniform("Density", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Tunnels", UniformType.COMBINED_IMAGE_SAMPLER);
      }

      Identifier id = Identifier.fromNamespaceAndPath("uranium", "distant_land/" + name(step));
      com.mojang.blaze3d.pipeline.RenderPipeline.Builder builder = RenderPipeline.builder()
         .withLocation(id)
         .withVertexShader(id)
         .withFragmentShader(id)
         .withBindGroupLayout(inputs.build())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false);

      for (int i = 0; i < targets; i++) {
         builder.withColorTargetState(i, ColorTargetState.DEFAULT);
      }

      return builder.build();
   }

   boolean isReady() {
      if (this.done < this.pending.length && !this.broken && this.pending[this.done].isDone()) {
         try {
            CompiledRenderPipeline pipeline = ((Pending)this.pending[this.done].join()).finishCompile();
            this.broken = pipeline == null;
            this.ready[this.done++] = pipeline;
         } catch (RuntimeException e) {
            Uranium.LOGGER.warn("The graphics card does not take the programs for distant land", e);
            this.broken = true;
         }
      }

      return !this.broken && this.done == this.pending.length;
   }

   boolean isBroken() {
      return this.broken;
   }

   CompiledRenderPipeline get(CardPipelines.Step step) {
      return this.ready[step.ordinal()];
   }

   RenderPassLayout layout(CardPipelines.Step step) {
      return this.layouts[step.ordinal()];
   }

   private record Source(String text) implements ShaderSource {
      @Override
      public String getShader(Identifier id, ShaderType type) {
         return type == ShaderType.VERTEX ? LandPrograms.vertex() : this.text;
      }

      @Override
      public CachedIncludeSource getInclude(Identifier id) {
         return CachedIncludeSource.createError("Nothing to include");
      }

      @Override
      public void close() {
      }
   }

   enum Step {
      COLUMNS,
      DENSITY,
      BLOCKS,
      SURFACE;
   }
}
