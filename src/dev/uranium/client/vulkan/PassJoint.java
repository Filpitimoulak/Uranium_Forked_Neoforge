package dev.uranium.client.vulkan;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkClearAttachment;
import org.lwjgl.vulkan.VkClearRect;
import org.lwjgl.vulkan.VkCommandBuffer;

/** Whether two passes can be one for the card. Between two passes the card finishes everything and waits, within one it doesn't. */
public final class PassJoint {
   private static final int DEPTH = 2;

   private PassJoint() {
   }

   /** What a pass throws away at its end can't be drawn on, and one with several steps is over after its last one. */
   public static boolean canStayOpen(@Nullable RenderPassDescriptor pass) {
      if (pass == null || pass.layout().subpasses().size() != 1) {
         return false;
      }

      for (RenderPassDescriptor.Attachment attachment : pass.attachments()) {
         if (!attachment.store()) {
            return false;
         }
      }

      return true;
   }

   /** The same pictures in the same places, and nothing is emptied but the depth. */
   public static boolean fits(@Nullable RenderPassDescriptor open, RenderPassDescriptor next) {
      if (open == null || !canStayOpen(next) || !open.layout().equals(next.layout()) || !open.renderArea().equals(next.renderArea())) {
         return false;
      }

      List<RenderPassDescriptor.Attachment> there = open.attachments();
      List<RenderPassDescriptor.Attachment> wanted = next.attachments();
      if (there.size() != wanted.size()) {
         return false;
      }

      for (int i = 0; i < wanted.size(); i++) {
         RenderPassDescriptor.Attachment attachment = wanted.get(i);
         var format = attachment.textureView().texture().getFormat();
         if (attachment.textureView() != there.get(i).textureView()
            || attachment.clearValue() != null && (!format.hasDepthAspect() || format.hasStencilAspect())) {
            return false;
         }
      }

      return true;
   }

   /** The clear the pass would have begun with. In an open pass it has its place in the order of the draws. */
   public static void clearDepth(VkCommandBuffer commands, RenderPassDescriptor pass) {
      for (RenderPassDescriptor.Attachment attachment : pass.attachments()) {
         if (attachment.clearValue() != null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
               VkClearAttachment.Buffer clear = VkClearAttachment.calloc(1, stack).aspectMask(DEPTH);
               clear.clearValue().depthStencil().depth(attachment.clearValue().depth());
               VkClearRect.Buffer where = VkClearRect.calloc(1, stack).layerCount(1);
               where.rect().offset().set(pass.renderArea().x(), pass.renderArea().y());
               where.rect().extent().set(pass.renderArea().width(), pass.renderArea().height());
               VK12.vkCmdClearAttachments(commands, clear, where);
            }
         }
      }
   }
}
