package dev.uranium.client.menu.draw;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.uranium.client.menu.glow.Glow;
import dev.uranium.client.menu.text.Shape;
import dev.uranium.client.menu.widget.Picture;
import dev.uranium.client.vulkan.VulkanAccess;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class Atlas implements AutoCloseable {
   static final int SIZE = 2048;
   private static final int BYTES_PER_PIXEL = 4;
   private static final int USAGE = 5;
   /** Those still open, so that none is left when the device ends. */
   private static final List<Atlas> OPEN = new ArrayList<>();
   private final GpuTexture texture;
   private final GpuTextureView view;
   private final TextureSetup setup;
   private final Shelves shelves = new Shelves(2048);
   private final Reference2ObjectOpenHashMap<Object, Atlas.Place> places = new Reference2ObjectOpenHashMap();
   private final Atlas.Place white;
   private ByteBuffer pixels = MemoryUtil.memAlloc(16384);
   private boolean full;

   Atlas() {
      this.texture = RenderSystem.getDevice().createTexture("Uranium menus", 5, GpuFormat.RGBA8_UNORM, 2048, 2048, 1, 1);
      this.view = RenderSystem.getDevice().createTextureView(this.texture);
      this.setup = TextureSetup.singleTexture(this.view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
      this.white = this.addWhite();
      if (OPEN.isEmpty()) {
         VulkanAccess.beforeClose(() -> List.copyOf(OPEN).forEach(Atlas::close));
      }

      OPEN.add(this);
   }

   private Atlas.Place addWhite() {
      Atlas.Place place = new Atlas.Place(this.shelves.place(1, 1), 0);
      this.upload(place, 1, 1, i -> -1);
      return place;
   }

   TextureSetup setup() {
      return this.setup;
   }

   Atlas.Place white() {
      return this.white;
   }

   void startFrame() {
      if (this.full) {
         this.full = false;
         this.places.clear();
         this.shelves.clear();
         this.shelves.place(1, 1);
      }
   }

   private Atlas.@Nullable Place place(Object thing, int width, int height, int version) {
      int position = this.shelves.place(width, height);
      if (position == -1) {
         this.full = true;
         return null;
      } else {
         Atlas.Place place = new Atlas.Place(position, version);
         this.places.put(thing, place);
         return place;
      }
   }

   Atlas.@Nullable Place of(Shape shape) {
      Atlas.Place place = (Atlas.Place)this.places.get(shape);
      if (place == null && (place = this.place(shape, shape.width(), shape.height(), 0)) != null) {
         this.upload(place, shape.width(), shape.height(), i -> shape.lit()[i] ? -1 : 0);
      }

      return place;
   }

   Atlas.@Nullable Place of(Glow glow) {
      Atlas.Place place = (Atlas.Place)this.places.get(glow);
      if (place == null && (place = this.place(glow, glow.width(), glow.height(), 0)) != null) {
         this.upload(place, glow.width(), glow.height(), i -> glow.argb()[i] & 16777215);
      }

      return place;
   }

   Atlas.@Nullable Place of(Picture picture) {
      Atlas.Place place = (Atlas.Place)this.places.get(picture);
      if (place == null) {
         place = this.place(picture, picture.width(), picture.height(), picture.version() - 1);
      }

      if (place != null && place.version != picture.version()) {
         place.version = picture.version();
         this.upload(place, picture.width(), picture.height(), i -> premultiplied(picture.argb()[i]));
      }

      return place;
   }

   private static int premultiplied(int argb) {
      int alpha = argb >>> 24;
      if (alpha != 255 && alpha != 0) {
         int result = alpha << 24;

         for (int shift = 0; shift < 24; shift += 8) {
            result |= ((argb >> shift & 0xFF) * alpha + 127) / 255 << shift;
         }

         return result;
      } else {
         return alpha == 0 ? 0 : argb;
      }
   }

   private void upload(Atlas.Place place, int width, int height, IntUnaryOperator argb) {
      int left = Math.max(0, place.x - 1);
      int top = Math.max(0, place.y - 1);
      int right = Math.min(2048, place.x + width + 1);
      int bottom = Math.min(2048, place.y + height + 1);
      int columns = right - left;
      int rows = bottom - top;
      int offsetX = place.x - left;
      int offsetY = place.y - top;
      int count = columns * rows;
      if (this.pixels.capacity() < count * 4) {
         MemoryUtil.memFree(this.pixels);
         this.pixels = MemoryUtil.memAlloc(count * 4);
      }

      this.pixels.clear();
      long address = MemoryUtil.memAddress(this.pixels);

      for (int i = 0; i < count; i++) {
         int sx = i % columns - offsetX;
         int sy = i / columns - offsetY;
         int pixel = sx >= 0 && sx < width && sy >= 0 && sy < height ? argb.applyAsInt(sy * width + sx) : 0;
         MemoryUtil.memPutInt(address + i * 4L, ARGB.toABGR(pixel));
      }

      this.pixels.limit(count * 4);
      RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, this.pixels, 0, 0, left, top, columns, rows);
   }

   @Override
   public void close() {
      if (OPEN.remove(this)) {
         this.view.close();
         this.texture.close();
         MemoryUtil.memFree(this.pixels);
      }
   }

   static final class Place {
      final int x;
      final int y;
      private int version;

      private Place(int position, int version) {
         this.x = position & 65535;
         this.y = position >>> 16;
         this.version = version;
      }
   }
}
