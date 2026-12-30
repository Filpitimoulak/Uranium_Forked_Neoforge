package dev.uranium.client.sky;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.Uranium;
import dev.uranium.client.distant.Haze;
import dev.uranium.client.vulkan.VulkanAccess;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/** The clouds from where Minecraft's end to {@link CloudRange}: the same cells as one flat ring, worked out by the graphics card. */
public final class FarClouds {
   private static final float CELL = 12.0F;
   private static final float THICK = 4.0F;
   private static final int CORNERS = 48 * 6 * 6;
   private static final RenderPipeline PIPELINE = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("uranium", "pipeline/far_clouds"))
      .withVertexShader(Identifier.fromNamespaceAndPath("uranium", "core/far_clouds"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("uranium", "core/far_clouds"))
      .withBindGroupLayout(BindGroupLayouts.PROJECTION)
      .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
      .withBindGroupLayout(BindGroupLayouts.FOG)
      .withBindGroupLayout(BindGroupLayout.builder().withUniform("CloudCells", UniformType.COMBINED_IMAGE_SAMPLER).build())
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withDepthStencilState(DepthStencilState.DEFAULT)
      .withCull(false)
      .build();
   private static long @Nullable [] shown;
   private static @Nullable GpuTexture texture;
   private static @Nullable GpuTextureView view;
   private static @Nullable GpuSampler sampler;
   private static boolean closes;
   private static boolean broken;
   private static boolean ready;
   private static final Vector4f COLOR = new Vector4f();
   private static final Vector3f OFFSET = new Vector3f();
   private static final Matrix4f NUMBERS = new Matrix4f();

   private FarClouds() {
   }

   /** Before the pass begins, with the numbers that Minecraft's clouds get. */
   public static void prepare(
      long[] cells, int width, int height, int color, boolean fancy, float bottom, int range, Vec3 camera, long time, float partialTicks
   ) {
      int reach = CloudRange.blocks();
      ready = reach > range * 16 && !broken;
      if (!ready) {
         if (texture != null && reach == 0) {
            close();
         }

         return;
      }

      if (shown != cells) {
         upload(cells, width, height);
      }

      double x = camera.x + ((float)(time % (width * 400L)) + partialTicks) * 0.030000001F;
      double z = camera.z + 3.96F;
      x -= Mth.floor(x / (width * 12.0)) * (width * 12.0);
      z -= Mth.floor(z / (height * 12.0)) * (height * 12.0);
      int cellX = Mth.floor(x / 12.0);
      int cellZ = Mth.floor(z / 12.0);
      float under = (float)(bottom - camera.y);
      boolean above = under + THICK < 0.0F;
      boolean below = under > 0.0F;
      float layer = above ? under + THICK : (below ? under : under + 0.5F * THICK);
      // From the side that is seen, to the other one.
      float through = above ? -THICK : (below ? THICK : 0.0F);
      COLOR.set(ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color), ARGB.alphaFloat(color));
      OFFSET.set((float)(cellX * 12.0 - x), layer, (float)(cellZ * 12.0 - z));
      NUMBERS.zero();
      NUMBERS.setColumn(0, new Vector4f(cellX, cellZ, Mth.ceil(range * 16 / CELL), reach));
      NUMBERS.setColumn(1, new Vector4f(fancy ? through : 0.0F, fancy && !above ? 0.7F : 1.0F, 0.8F, 0.0F));
      // The same air as the land has, from where Minecraft's clouds end.
      NUMBERS.setColumn(2, new Vector4f(range * 16, 1.0F / Haze.length(), Fog.isShown() ? Haze.most() / 1000.0F : 0.0F, (float)camera.y));
      NUMBERS.setColumn(3, new Vector4f(Haze.sea(), 1.0F / Haze.HEIGHT, 0.0F, 0.0F));
   }

   /** After Minecraft's clouds, in the same pass. */
   public static void draw(RenderPass pass) {
      if (!ready || view == null) {
         return;
      }

      CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(PIPELINE, pass.activeSubpass());
      if (compiled == null) {
         broken = true;
         Uranium.LOGGER.error("The graphics card does not take the shader for clouds far away, they end where Minecraft's do");
         return;
      }

      pass.pushDebugGroup(() -> "Far clouds");
      RenderSystem.bindDefaultUniforms(pass);
      pass.setPipeline(compiled);
      pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR, OFFSET, NUMBERS));
      pass.setUniform("CloudCells", view, sampler);
      pass.draw(CORNERS, 1, 0, 0);
      pass.popDebugGroup();
   }

   /** How much of each cell is cloud, and the mean of it for what is far away. */
   private static void upload(long[] cells, int width, int height) {
      close();
      int levels = 1 + Mth.log2(Math.min(width, height));
      texture = RenderSystem.getDevice()
         .createTexture(() -> "Far clouds", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.R8_UNORM, width, height, 1, levels);
      view = RenderSystem.getDevice().createTextureView(texture);
      sampler = RenderSystem.getDevice()
         .createSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, 16, OptionalDouble.empty());
      float[] cover = new float[width * height];

      for (int i = 0; i < cover.length; i++) {
         cover[i] = cells[i] == 0L ? 0.0F : 1.0F;
      }

      int w = width;
      int h = height;

      for (int level = 0; level < levels; level++) {
         ByteBuffer bytes = MemoryUtil.memAlloc(w * h);

         try {
            for (int i = 0; i < w * h; i++) {
               bytes.put(i, (byte)Math.round(cover[i] * 255.0F));
            }

            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, bytes, level, 0, 0, 0, w, h);
         } finally {
            MemoryUtil.memFree(bytes);
         }

         int nextW = Math.max(w / 2, 1);
         int nextH = Math.max(h / 2, 1);
         float[] next = new float[nextW * nextH];

         for (int z = 0; z < nextH; z++) {
            for (int x = 0; x < nextW; x++) {
               int right = Math.min(2 * x + 1, w - 1);
               int down = Math.min(2 * z + 1, h - 1) * w;
               next[x + z * nextW] = 0.25F * (cover[2 * x + 2 * z * w] + cover[right + 2 * z * w] + cover[2 * x + down] + cover[right + down]);
            }
         }

         cover = next;
         w = nextW;
         h = nextH;
      }

      shown = cells;
      if (!closes) {
         closes = true;
         VulkanAccess.beforeClose(FarClouds::close);
      }
   }

   private static void close() {
      if (texture != null) {
         view.close();
         texture.close();
         sampler.close();
         texture = null;
         view = null;
         sampler = null;
         shown = null;
      }
   }
}
