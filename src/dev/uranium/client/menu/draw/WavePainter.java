package dev.uranium.client.menu.draw;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.menu.motion.PauseWave;
import java.nio.ByteBuffer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

public final class WavePainter implements AutoCloseable {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("uranium", "pipeline/pause_wave"))
      .withVertexShader("core/screentriangle")
      .withFragmentShader(Identifier.fromNamespaceAndPath("uranium", "core/pause_wave"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("SceneColor", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("SceneDepth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Wave", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .build();
   private static final int BYTES = new Std140SizeCalculator()
      .putVec3()
      .putFloat()
      .putVec3()
      .putFloat()
      .putVec3()
      .putFloat()
      .putVec2()
      .putVec2()
      .putVec2()
      .putFloat()
      .putFloat()
      .putFloat()
      .get();
   private static final int CELL = 4;
   private final GpuBuffer values = RenderSystem.getDevice().createBuffer(() -> "Uranium pause wave", 136, BYTES);
   private @Nullable TextureTarget scene;
   private @Nullable TextureTarget picture;
   private @Nullable GuiElementRenderState element;
   private double elementScale;
   private final Vector3f right = new Vector3f();
   private final Vector3f up = new Vector3f();
   private final Vector3f forward = new Vector3f();
   private final Matrix4f projection = new Matrix4f();
   private boolean hasDepth;
   private float maxDistance;

   public static boolean works() {
      return RenderSystem.getCompiledPipelineNullable(PIPELINE, RenderPassLayouts.COLOR_ONLY.subpass(0)) != null;
   }

   public boolean fits(int width, int height) {
      return this.picture != null && this.picture.width == width && this.picture.height == height;
   }

   public void resize(int width, int height) {
      this.forgetScene();
      if (this.picture != null) {
         this.picture.destroyBuffers();
      }

      this.element = null;
      this.picture = new TextureTarget("Uranium dark world", width, height, GpuFormat.RGBA8_UNORM, null);
      RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.picture.getColorTexture(), new Vector4f(0.0F, 0.0F, 0.0F, 1.0F));
   }

   public boolean hasScene() {
      return this.scene != null;
   }

   public void forgetScene() {
      if (this.scene != null) {
         this.scene.destroyBuffers();
         this.scene = null;
      }
   }

   public void capture(RenderTarget world, CameraRenderState camera, int distance) {
      if (this.scene == null || this.scene.width != world.width || this.scene.height != world.height) {
         this.forgetScene();
         this.scene = new TextureTarget(
            "Uranium world",
            world.width,
            world.height,
            world.getColorTexture().getFormat(),
            world.getDepthTexture() == null ? null : world.getDepthTexture().getFormat()
         );
      }

      this.scene.copyColorFrom(world);
      this.hasDepth = this.scene.hasDepth();
      if (this.hasDepth) {
         this.scene.copyDepthFrom(world);
      }

      this.projection.set(camera.projectionMatrix);
      camera.orientation.transform(this.right.set(1.0F, 0.0F, 0.0F));
      camera.orientation.transform(this.up.set(0.0F, 1.0F, 0.0F));
      camera.orientation.transform(this.forward.set(0.0F, 0.0F, -1.0F));
      this.maxDistance = 17.92F * distance + 28.0F;
   }

   public void paintPicture(PauseWave wave, double guiScale) {
      this.paint(this.picture.getColorTextureView(), wave, guiScale);
   }

   public void paint(GpuTextureView to, PauseWave wave, double guiScale) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         ByteBuffer data = Std140Builder.onStack(stack, BYTES)
            .putVec3(this.right.x, this.right.y, this.right.z)
            .putFloat(this.maxDistance)
            .putVec3(this.up.x, this.up.y, this.up.z)
            .putFloat((float)(4.0 * guiScale))
            .putVec3(this.forward.x, this.forward.y, this.forward.z)
            .putFloat((float)wave.time())
            .putVec2(1.0F / this.projection.m00(), 1.0F / this.projection.m11())
            .putVec2(this.scene.width, this.scene.height)
            .putVec2(this.projection.m22(), this.projection.m32())
            .putFloat(wave.isDarkeningWave() ? 1.0F : 0.0F)
            .putFloat(wave.isSweeping() ? 1.0F : 0.0F)
            .putFloat(this.hasDepth ? 1.0F : 0.0F)
            .get();
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.values.slice(), data);
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var10) {
               var12.addSuppressed(var10);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

      GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Uranium pause wave", RenderPassLayouts.COLOR_ONLY, to)) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
         pass.setUniform("SceneColor", this.scene.getColorTextureView(), sampler);
         pass.setUniform("SceneDepth", this.hasDepth ? this.scene.getDepthTextureView() : this.scene.getColorTextureView(), sampler);
         pass.setUniform("Wave", this.values);
         pass.draw(3, 1, 0, 0);
      }
   }

   public GuiElementRenderState element(double guiScale) {
      if (this.element == null || this.elementScale != guiScale) {
         int width = (int)Math.ceil(this.picture.width / guiScale);
         int height = (int)Math.ceil(this.picture.height / guiScale);
         this.elementScale = guiScale;
         this.element = new BlitRenderState(
            GuiPipeline.OPAQUE_TEXTURED_BACKGROUND,
            TextureSetup.singleTexture(this.picture.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)),
            new Matrix3x2f(),
            0,
            0,
            width,
            height,
            0.0F,
            (float)(width * guiScale / this.picture.width),
            1.0F,
            (float)(1.0 - height * guiScale / this.picture.height),
            -1,
            null
         );
      }

      return this.element;
   }

   @Override
   public void close() {
      this.forgetScene();
      if (this.picture != null) {
         this.picture.destroyBuffers();
         this.picture = null;
         this.element = null;
      }

      this.values.close();
   }
}
