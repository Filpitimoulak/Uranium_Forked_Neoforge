package dev.uranium.client.menu.preview;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.uranium.Uranium;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The pictures in the game: read by Java's ImageIO on a thread of its own, in memory (no file in the temp folder), then uploaded on the render thread as
 * textures with a linear filter, and released again when given back. Minecraft's own reader takes PNG only.
 */
final class GamePictures implements Preview.Pictures {
   static final GamePictures INSTANCE = new GamePictures();

   private GamePictures() {
   }

   @Override
   public Read read(String setting, List<String> files) {
      return new GameRead(setting, CompletableFuture.supplyAsync(() -> files.stream().map(GamePictures::decode).toList()));
   }

   /** A picture as read, before it is a texture. */
   private record Decoded(int width, int height, int[] argb) {
   }

   /** The game runs headless (its Main says so), so ImageIO starts no window of its own. */
   private static Decoded decode(String file) {
      try (InputStream in = GamePictures.class.getClassLoader().getResourceAsStream(PreviewList.FOLDER + file)) {
         if (in == null) throw new IOException(file + " is missing");
         BufferedImage image = ImageIO.read(new MemoryCacheImageInputStream(in));
         if (image == null) throw new IOException("ImageIO can't read " + file);
         if (!PreviewList.isSize(image.getWidth(), image.getHeight())) throw new IOException(file + " is " + image.getWidth() + " x " + image.getHeight());
         int[] argb = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
         return new Decoded(image.getWidth(), image.getHeight(), argb);
      } catch (IOException e) {
         throw new RuntimeException(e);
      }
   }

   private static final class GameRead implements Read {
      private final String setting;
      private @Nullable CompletableFuture<List<Decoded>> reading;
      private final List<Identifier> textures = new ArrayList<>();
      private boolean failed;

      private GameRead(String setting, CompletableFuture<List<Decoded>> reading) {
         this.setting = setting;
         this.reading = reading;
      }

      @Override
      public @Nullable List<Identifier> textures() {
         if (this.reading != null && this.reading.isDone()) this.upload();
         return this.reading == null && !this.failed ? this.textures : null;
      }

      @Override
      public boolean failed() {
         if (this.reading != null && this.reading.isDone()) this.upload();
         return this.failed;
      }

      /** On the render thread, where textures() is asked. */
      private void upload() {
         CompletableFuture<List<Decoded>> reading = this.reading;
         this.reading = null;
         List<Decoded> pictures;
         try {
            pictures = reading.join();
         } catch (RuntimeException e) {
            Uranium.LOGGER.warn("Could not read a picture of a setting", e);
            this.failed = true;
            return;
         }
         for (int i = 0; i < pictures.size(); i++) {
            Identifier place = Identifier.fromNamespaceAndPath("uranium", "preview/" + this.setting + "/" + i);
            Decoded picture = pictures.get(i);
            int[] argb = picture.argb();
            try (NativeImage image = new NativeImage(picture.width(), picture.height(), false)) {
               for (int p = 0; p < argb.length; p++) image.setPixel(p % picture.width(), p / picture.width(), argb[p] | 0xFF000000);
               Minecraft.getInstance().getTextureManager().registerProvider(place, new ExternalTextureProvider(TextureResources.from2dImage(place::toString, image,
                  RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))));
            }
            this.textures.add(place);
         }
      }

      @Override
      public void giveBack() {
         for (Identifier texture : this.textures) Minecraft.getInstance().getTextureManager().release(texture);
         this.textures.clear();
         if (this.reading != null) this.reading.cancel(false);
         this.reading = null;
      }
   }
}
