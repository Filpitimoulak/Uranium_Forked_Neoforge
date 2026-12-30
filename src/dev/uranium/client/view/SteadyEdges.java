package dev.uranium.client.view;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.Uranium;
import dev.uranium.client.mixin.core.OutlineAccessor;
import dev.uranium.client.vulkan.VulkanAccess;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** The step of Smooth Edges that works over time: a shift of the picture by parts of a pixel, and the mean of the last frames. The hand comes after it. */
final class SteadyEdges {
   private static final int TURNS = 8;
   /** Far land begins where a block is only so many pixels large, and is all far where it has so many. */
   private static final double BEGINS = 2.5;
   private static final double FAR = 1.25;
   /** How much the new frame counts there, and how many times the spread around the pixel the limits are away. Elsewhere it is 0.1 and 1.25. */
   private static final float CALM_PART = 0.04F;
   private static final float CALM_WIDTH = 3.0F;
   private static final RenderPassLayout FINE = RenderPassLayout.simple("Steady edges", GpuFormat.RGBA16_FLOAT);
   private static final RenderPipeline MIX = screen(
      "steady_edges",
      BindGroupLayout.builder()
         .withUniform("SteadyNow", UniformType.COMBINED_IMAGE_SAMPLER)
         .withUniform("SteadyDepth", UniformType.COMBINED_IMAGE_SAMPLER)
         .withUniform("SteadyBefore", UniformType.COMBINED_IMAGE_SAMPLER)
         .build()
   );
   private static final RenderPipeline SHOW = screen(
      "steady_show", BindGroupLayout.builder().withUniform("SteadyBefore", UniformType.COMBINED_IMAGE_SAMPLER).build()
   );
   private static final GpuTexture[] TEXTURES = new GpuTexture[2];
   private static final GpuTextureView[] VIEWS = new GpuTextureView[2];
   private static final Matrix4d LAST = new Matrix4d();
   private static Vec3 lastPlace = Vec3.ZERO;
   private static @Nullable Object lastLevel;
   private static boolean hasLast;
   private static boolean shifted;
   private static float shiftX;
   private static float shiftY;
   private static int turn;
   private static boolean broken;
   private static boolean closes;

   private SteadyEdges() {
   }

   private static RenderPipeline screen(String name, BindGroupLayout own) {
      return RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("uranium", "pipeline/" + name))
         .withVertexShader(Identifier.withDefaultNamespace("core/screentriangle"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("uranium", "core/" + name))
         .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
         .withBindGroupLayout(own)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .build();
   }

   static boolean isBroken() {
      return broken;
   }

   static void again() {
      broken = false;
   }

   /** Before anything reads the matrix of this frame. */
   static void shift(Matrix4f projection, int width, int height) {
      shifted = !broken;
      if (shifted) {
         turn = turn % TURNS + 1;
         // The outlines of glowing mobs are laid over the picture afterwards, they would shake.
         float much = ((OutlineAccessor)Minecraft.getInstance().levelRenderer).uranium$hasOutlines() ? 0.0F : 2.0F;
         shiftX = (part(turn, 2) - 0.5F) * much / width;
         shiftY = (part(turn, 3) - 0.5F) * much / height;
         projection.translateLocal(shiftX, shiftY, 0.0F);
      }
   }

   /** Halton's row: places that fill the pixel evenly. */
   private static float part(int index, int base) {
      float result = 0.0F;
      float size = 1.0F;

      for (int i = index; i > 0; i /= base) {
         size /= base;
         result += size * (i % base);
      }

      return result;
   }

   static void draw(RenderTarget main, CameraRenderState camera) {
      if (!shifted) {
         hasLast = false;
         return;
      }

      shifted = false;
      if (TEXTURES[0] == null || TEXTURES[0].getWidth(0) != main.width || TEXTURES[0].getHeight(0) != main.height) {
         try {
            open(main.width, main.height);
         } catch (RuntimeException e) {
            close();
            broken = true;
            Uranium.LOGGER.error("No room for the pictures of Smooth Edges (TAA), so it is off", e);
            return;
         }
      }

      Matrix4d now = new Matrix4d(VulkanAccess.levelProjection(camera.projectionMatrix, new Matrix4f()))
         .translateLocal(-shiftX, -shiftY, 0.0)
         .mul(new Matrix4d(camera.viewRotationMatrix));
      ClientLevel level = Minecraft.getInstance().level;
      Vec3 moved = camera.pos.subtract(lastPlace);
      if (level == null) {
         hasLast = false;
         return;
      }

      boolean fits = hasLast && level == lastLevel && moved.lengthSqr() < 1024.0;
      Matrix4f back = new Matrix4f();
      if (fits) {
         back.set(new Matrix4d(LAST).translate(moved.x, moved.y, moved.z).mul(new Matrix4d(now).invert()));
      }

      Matrix4f numbers = new Matrix4f().zero();
      numbers.setColumn(0, new Vector4f(fits ? 1.0F : 0.0F, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1.0F : 0.0F, level.getRainLevel(1.0F), 0.0F));
      // How many pixels a block has, one block away.
      double pixels = Math.abs(camera.projectionMatrix.m11()) * main.height / 2.0;
      numbers.setColumn(1, new Vector4f(depth(now, camera, pixels / BEGINS), depth(now, camera, pixels / FAR), CALM_PART, CALM_WIDTH));
      int to = turn & 1;
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

      try (RenderPass pass = encoder.createRenderPass(() -> "Steady edges", FINE, VIEWS[to], Optional.empty())) {
         if (!use(pass, MIX)) {
            return;
         }

         pass.setUniform(
            "DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(back, new Vector4f(1.0F), new Vector3f(), numbers)
         );
         pass.setUniform("SteadyNow", main.getColorTextureView(), nearest);
         pass.setUniform("SteadyDepth", main.getDepthTextureView(), nearest);
         pass.setUniform("SteadyBefore", VIEWS[1 - to], RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         pass.draw(3, 1, 0, 0);
      }

      try (RenderPass pass = encoder.createRenderPass(() -> "Steady edges shown", RenderPassLayouts.COLOR_ONLY, main.getColorTextureView(), Optional.empty())) {
         if (!use(pass, SHOW)) {
            return;
         }

         pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f()));
         pass.setUniform("SteadyBefore", VIEWS[to], nearest);
         pass.draw(3, 1, 0, 0);
      }

      LAST.set(now);
      lastPlace = camera.pos;
      lastLevel = level;
      hasLast = true;
   }

   /** What the picture of depth holds for something so many blocks in front of the camera. */
   private static float depth(Matrix4d screen, CameraRenderState camera, double blocks) {
      Vector4d place = new Vector4d(new Matrix4d(camera.viewRotationMatrix).invert().transformDirection(new Vector3d(0.0, 0.0, -blocks)), 1.0).mul(screen);
      double depth = place.z / place.w;
      return (float)(RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? depth : depth * 0.5 + 0.5);
   }

   private static boolean use(RenderPass pass, RenderPipeline pipeline) {
      CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(pipeline, pass.activeSubpass());
      if (compiled == null) {
         broken = true;
         hasLast = false;
         Uranium.LOGGER.error("The graphics card does not take the shader {}, Smooth Edges is off", pipeline.getLocation());
         return false;
      }

      pass.setPipeline(compiled);
      return true;
   }

   private static void open(int width, int height) {
      close();

      for (int i = 0; i < 2; i++) {
         TEXTURES[i] = RenderSystem.getDevice()
            .createTexture(
               () -> "Steady edges",
               GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
               GpuFormat.RGBA16_FLOAT,
               width,
               height,
               1,
               1
            );
         VIEWS[i] = RenderSystem.getDevice().createTextureView(TEXTURES[i]);
      }

      if (!closes) {
         closes = true;
         VulkanAccess.beforeClose(SteadyEdges::close);
      }
   }

   static void close() {
      hasLast = false;
      shifted = false;
      lastLevel = null;

      for (int i = 0; i < 2; i++) {
         // One without the other: when the memory ended in between.
         if (VIEWS[i] != null) {
            VIEWS[i].close();
            VIEWS[i] = null;
         }

         if (TEXTURES[i] != null) {
            TEXTURES[i].close();
            TEXTURES[i] = null;
         }
      }
   }
}
