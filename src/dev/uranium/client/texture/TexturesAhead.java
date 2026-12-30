package dev.uranium.client.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.uranium.client.vulkan.VulkanAccess;
import java.nio.LongBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkFramebufferCreateInfo;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderPassBeginInfo;
import org.lwjgl.vulkan.VkSubpassBeginInfo;
import org.lwjgl.vulkan.VkSubpassEndInfo;
import org.lwjgl.vulkan.VkViewport;

/**
 * What the next tick draws into an atlas is known as soon as the last one is over. So the commands for it are written in the frames between, one
 * mipmap level in each, and the tick only hands them in. Before that it compares: only if the game now wants exactly these draws are they used.
 */
public final class TexturesAhead {
   /** The switch of the part. Also changed by tests. */
   static boolean on;
   /** The switch of terrain.textures_later: the game's own counting for a tick is done in the frame after it. */
   static boolean later;
   private static final List<TexturesAhead> ALL = new ArrayList<>();
   /** The game's own tick of an atlas is running, or our later one. */
   private static boolean counting;
   /** How often something else moved a texture on. */
   private static int strangeMoves;
   /** The frame with the tick has enough to do. */
   private static boolean ticked;
   private final VulkanDevice device;
   private final MovingTextures textures;
   private final Draws next = new Draws();
   private final Deque<VkCommandBuffer> free = new ArrayDeque<>();
   private long pool;
   private GpuTextureView @Nullable [] levels;
   private long[] framebuffers = new long[0];
   private long renderPass;
   private @Nullable VkCommandBuffer commands;
   private int written;
   private int handedIn;
   private List<SpriteContents.AnimationState> states = List.of();
   /** The picture is a tick further than the game's numbers of these textures. */
   private boolean behind;
   /** What comes next was worked out from the game's numbers as they are now. */
   private boolean ready;
   private int strangeMovesThen;
   private @Nullable CompiledRenderPipeline blit;
   private @Nullable CompiledRenderPipeline blend;
   private int skipped;

   TexturesAhead(VulkanDevice device, MovingTextures textures) {
      this.device = device;
      this.textures = textures;
      ALL.add(this);
   }

   public static void switchOn() {
      on = true;
   }

   public static void switchOnLater() {
      later = true;
   }

   /** Somebody calls AnimationState.tick. */
   public static void moved() {
      if (!counting) {
         strangeMoves++;
      }
   }

   /** Around the game's own tick of an atlas. */
   public static void counting(boolean now) {
      counting = now;
   }

   /** Once in every frame. */
   public static void frame() {
      if (ticked) {
         ticked = false;
         return;
      }

      boolean caughtUp = false;

      for (TexturesAhead one : ALL) {
         caughtUp |= one.behind;
         one.catchUp();
      }

      if (caughtUp) {
         return;
      }

      for (TexturesAhead one : ALL) {
         if (one.writeLevel()) {
            return;
         }
      }
   }

   /**
    * A whole tick of the atlas, if all of it is ready: only the commands are handed in. The game's numbers follow in the next frame, nothing reads them
    * before that. False: nothing was done.
    */
   boolean tickLater() {
      this.catchUp();
      boolean ready = this.ready && this.strangeMovesThen == strangeMoves && this.levels != null;
      this.ready = false;
      if (!later || !ready || !this.next.isEmpty() && this.written < this.levels.length) {
         return false;
      }

      // After a change of the shaders the commands would still have the old ones.
      if (this.blit == null || this.blit != MovingTextures.compiled(RenderPipelines.ANIMATE_SPRITE_BLIT)
         || this.blend != MovingTextures.compiled(RenderPipelines.ANIMATE_SPRITE_INTERPOLATE)) {
         return false;
      }

      if (!this.next.isEmpty()) {
         this.send();
      }

      this.behind = true;
      this.skipped++;
      ticked = true;
      return true;
   }

   /** What the game does with its numbers in a tick. Before anything else looks at them. */
   void catchUp() {
      if (this.behind) {
         this.behind = false;

         counting = true;

         try {
            for (SpriteContents.AnimationState state : this.states) {
               state.tick();
            }
         } finally {
            counting = false;
         }

         this.lookAhead(this.states, this.levels);
      }
   }

   /** Which pipelines the commands are written with. */
   void pipelines(CompiledRenderPipeline blit, CompiledRenderPipeline blend) {
      this.blit = blit;
      this.blend = blend;
   }

   /** How many ticks only handed in what was ready. */
   int skipped() {
      return this.skipped;
   }

   /** The atlas is up to date. Looks up what comes next. */
   void ticked(List<SpriteContents.AnimationState> states, GpuTextureView[] levels) {
      ticked = true;
      this.lookAhead(states, levels);
   }

   private void lookAhead(List<SpriteContents.AnimationState> states, GpuTextureView[] levels) {
      this.states = states;
      this.forget();
      if (!this.textures.hasPipelines()) {
         return;
      }

      if (this.levels != levels) {
         this.forgetFramebuffers();
         this.levels = levels;
      }

      for (SpriteContents.AnimationState state : states) {
         long step = ((MovingState)state).uranium$nextStep();
         if (step >= 0L) {
            this.next.add(state, step);
         }
      }

      this.strangeMovesThen = strangeMoves;
      this.ready = true;
   }

   /** False: nothing was done, these are other draws than the expected ones. */
   boolean handIn(Draws now) {
      if (this.commands == null || !this.next.isSame(now)) {
         return false;
      }

      while (this.writeLevel()) {
      }

      this.send();
      return true;
   }

   private void send() {
      VkCommandBuffer done = this.commands;
      this.commands = null;
      VulkanAccess.check(VK12.vkEndCommandBuffer(done), "vkEndCommandBuffer(moving textures)");
      VulkanCommandEncoder encoder = this.device.createCommandEncoder();
      encoder.execute(done);
      encoder.queueForDestroy(() -> this.free.add(done));
      this.handedIn++;
   }

   /** How many ticks were prepared. */
   int handedIn() {
      return this.handedIn;
   }

   private boolean writeLevel() {
      if (this.levels == null || this.next.isEmpty() || this.written == this.levels.length) {
         return false;
      }

      try (MemoryStack stack = MemoryStack.stackPush()) {
         if (this.commands == null) {
            this.commands = this.begin(stack);
         }

         int level = this.written++;
         int width = this.levels[level].getWidth(0);
         int height = this.levels[level].getHeight(0);
         VkRect2D.Buffer area = VkRect2D.calloc(1, stack);
         area.extent().set(width, height);
         VkRenderPassBeginInfo info = VkRenderPassBeginInfo.calloc(stack)
            .sType$Default()
            .framebuffer(this.framebuffer(level, width, height, stack))
            .renderPass(this.renderPass)
            .renderArea(area.get(0));
         VK12.vkCmdBeginRenderPass2(this.commands, info, VkSubpassBeginInfo.calloc(stack).sType$Default().contents(VK12.VK_SUBPASS_CONTENTS_INLINE));
         VK12.vkCmdSetViewport(this.commands, 0, VkViewport.calloc(1, stack).width(width).height(height).maxDepth(1.0F));
         VK12.vkCmdSetScissor(this.commands, 0, area);
         this.textures.recordLevel(this.commands, this.next, level, this.levels.length);
         VK12.vkCmdEndRenderPass2(this.commands, VkSubpassEndInfo.calloc(stack).sType$Default());
         // Everything that comes later may read the atlas. The game waits in the same way after each of its passes.
         VulkanCommandEncoder.memoryBarrier(this.commands, stack);
      }

      return true;
   }

   private VkCommandBuffer begin(MemoryStack stack) {
      VkCommandBuffer buffer = this.free.poll();
      if (buffer == null) {
         if (this.pool == 0L) {
            LongBuffer out = stack.callocLong(1);
            VkCommandPoolCreateInfo info = VkCommandPoolCreateInfo.calloc(stack)
               .sType$Default()
               .flags(VK12.VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT)
               .queueFamilyIndex(this.device.graphicsQueue().queueFamilyIndex());
            VulkanAccess.check(VK12.vkCreateCommandPool(this.device.vkDevice(), info, null, out), "vkCreateCommandPool(moving textures)");
            this.pool = out.get(0);
         }

         PointerBuffer out = stack.callocPointer(1);
         VkCommandBufferAllocateInfo info = VkCommandBufferAllocateInfo.calloc(stack)
            .sType$Default()
            .commandPool(this.pool)
            .level(VK12.VK_COMMAND_BUFFER_LEVEL_PRIMARY)
            .commandBufferCount(1);
         VulkanAccess.check(VK12.vkAllocateCommandBuffers(this.device.vkDevice(), info, out), "vkAllocateCommandBuffers(moving textures)");
         buffer = new VkCommandBuffer(out.get(0), this.device.vkDevice());
      }

      // Beginning also empties what was written before.
      VkCommandBufferBeginInfo info = VkCommandBufferBeginInfo.calloc(stack).sType$Default().flags(VK12.VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
      VulkanAccess.check(VK12.vkBeginCommandBuffer(buffer, info), "vkBeginCommandBuffer(moving textures)");
      return buffer;
   }

   private long framebuffer(int level, int width, int height, MemoryStack stack) {
      if (this.framebuffers.length == 0) {
         this.framebuffers = new long[this.levels.length];
      }

      if (this.framebuffers[level] == 0L) {
         RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(() -> "Animate", RenderPassLayouts.COLOR_ONLY);
         builder.withAttachment(this.levels[level]);
         RenderPassDescriptor pass = builder.build(new RenderPass.RenderArea(0, 0, width, height));
         this.renderPass = this.device.renderpassCache().getRenderPass(pass.layout(), pass.attachments());
         LongBuffer out = stack.callocLong(1);
         VkFramebufferCreateInfo info = VkFramebufferCreateInfo.calloc(stack)
            .sType$Default()
            .renderPass(this.renderPass)
            .pAttachments(stack.longs(VulkanAccess.vkImageView(this.levels[level])))
            .width(width)
            .height(height)
            .layers(1);
         VulkanAccess.check(VK12.vkCreateFramebuffer(this.device.vkDevice(), info, null, out), "vkCreateFramebuffer(moving textures)");
         this.framebuffers[level] = out.get(0);
      }

      return this.framebuffers[level];
   }

   /** These commands never reached the card, so they can be written over at once. */
   void forget() {
      this.ready = false;
      this.next.clear();
      this.written = 0;
      if (this.commands != null) {
         VK12.vkResetCommandBuffer(this.commands, 0);
         this.free.add(this.commands);
         this.commands = null;
      }
   }

   private void forgetFramebuffers() {
      long[] old = this.framebuffers;
      this.framebuffers = new long[0];
      this.levels = null;
      if (old.length > 0) {
         this.device.createCommandEncoder().queueForDestroy(() -> {
            for (long framebuffer : old) {
               VK12.vkDestroyFramebuffer(this.device.vkDevice(), framebuffer, null);
            }
         });
      }
   }

   /** The card may still be at the last commands. */
   void close() {
      ALL.remove(this);
      this.behind = false;
      this.states = List.of();
      this.forget();
      this.forgetFramebuffers();
      long old = this.pool;
      this.pool = 0L;
      if (old != 0L) {
         this.device.createCommandEncoder().queueForDestroy(() -> VK12.vkDestroyCommandPool(this.device.vkDevice(), old, null));
      }
   }
}
