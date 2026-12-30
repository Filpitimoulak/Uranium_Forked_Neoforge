package dev.uranium.client.vulkan;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * The game clears the depth of the whole picture on its own before the hand and before the menus, and waits for it each time.
 * Here the clear waits for the next render pass that uses this depth and becomes the way that pass begins, which costs a card next to nothing.
 * Before the menus no pass uses it any more: the next one is the world of the next frame, which clears it itself.
 */
public final class DepthClears {
   private static @Nullable GpuTexture waiting;
   private static double value;
   private static boolean leftAlone;

   private DepthClears() {
   }

   /** Only for the depth of the main picture. The depth for the hand under an effect is read by a shader, which begins no pass with it. */
   public static boolean postpone(GpuTexture depth, double clear) {
      Minecraft game = Minecraft.getInstance();
      RenderTarget main = game == null || game.gameRenderer == null ? null : game.gameRenderer.mainRenderTarget();
      if (main == null || main.getDepthTexture() != depth || depth.getMipLevels() != 1 || depth.getFormat().hasStencilAspect()) {
         return false;
      }

      waiting = depth;
      value = clear;
      return true;
   }

   /** The pass with the clear in it. Runs {@code clearNow} first where that is not possible. */
   public static RenderPassDescriptor join(RenderPassDescriptor pass, Clear clearNow) {
      GpuTexture depth = waiting;
      if (depth == null || leftAlone) {
         return pass;
      }

      List<RenderPassDescriptor.Attachment> attachments = pass.attachments();

      for (int i = 0; i < attachments.size(); i++) {
         RenderPassDescriptor.Attachment attachment = attachments.get(i);
         if (attachment.textureView().texture() == depth) {
            waiting = null;
            if (!isWhole(pass.renderArea(), attachment.textureView())) {
               clearNow.clear(depth, value);
               return pass;
            }

            // It clears the depth itself or doesn't care what is in it.
            if (!attachment.load() || attachment.clearValue() != null) {
               return pass;
            }

            List<RenderPassDescriptor.Attachment> changed = new ArrayList<>(attachments);
            changed.set(
               i,
               new RenderPassDescriptor.Attachment(
                  attachment.textureView(),
                  true,
                  attachment.store(),
                  new RenderPassDescriptor.Attachment.ClearValue(new Vector4f(), (float)value, (byte)0)
               )
            );
            return new RenderPassDescriptor(pass.label(), pass.layout(), changed, pass.renderArea());
         }
      }

      return pass;
   }

   /** For a pass that has the depth with it but neither reads nor writes it. */
   public static <T> T keepWaiting(Supplier<T> makePass) {
      leftAlone = true;

      try {
         return makePass.get();
      } finally {
         leftAlone = false;
      }
   }

   /** Before a copy from or to this texture. */
   public static void catchUp(GpuTexture used, Clear clearNow) {
      if (waiting != null && waiting == used) {
         waiting = null;
         clearNow.clear(used, value);
      }
   }

   /** This texture was just cleared as a whole. */
   public static void forget(GpuTexture cleared) {
      if (waiting == cleared) {
         waiting = null;
      }
   }

   private static boolean isWhole(RenderPass.RenderArea area, GpuTextureView view) {
      return area.x() == 0 && area.y() == 0 && area.width() == view.getWidth(0) && area.height() == view.getHeight(0);
   }

   public interface Clear {
      void clear(GpuTexture depth, double value);
   }
}
