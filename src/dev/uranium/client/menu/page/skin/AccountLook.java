package dev.uranium.client.menu.page.skin;

import com.mojang.authlib.GameProfile;
import dev.uranium.Uranium;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.core.ClientAsset.DownloadedTexture;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

final class AccountLook {
   private final Minecraft game = Minecraft.getInstance();
   private final CompletableFuture<Supplier<PlayerSkin>> lookup;
   private @Nullable PlayerSkin seen;
   private @Nullable CompletableFuture<AccountLook.Pictures> reading;
   private AccountLook.Pictures pictures = new AccountLook.Pictures(null, null, false);

   AccountLook() {
      this(CompletableFuture.supplyAsync(Minecraft.getInstance()::getGameProfile, Util.ioPool()));
   }

   AccountLook(CompletableFuture<GameProfile> profile) {
      this.lookup = profile.thenApplyAsync(found -> this.game.getSkinManager().createLookup(found, false), this.game);
   }

   boolean update() {
      Supplier<PlayerSkin> lookup = this.lookup.isCompletedExceptionally() ? null : this.lookup.getNow(null);
      PlayerSkin now = lookup == null ? null : lookup.get();
      if (now != null && !now.equals(this.seen)) {
         this.seen = now;
         SkinManager manager = this.game.getSkinManager();
         this.reading = CompletableFuture.supplyAsync(
            () -> new AccountLook.Pictures(
               this.read(now.body(), manager.skinTextures.root, Garment::skin),
               this.read(now.cape(), manager.capeTextures.root, Garment::cape),
               now.model() == PlayerModelType.SLIM
            ),
            Util.ioPool()
         );
      }

      if (this.reading != null && this.reading.isDone()) {
         this.pictures = this.reading.join();
         this.reading = null;
         return true;
      } else {
         return false;
      }
   }

   private @Nullable Garment read(@Nullable Texture texture, Path downloads, Rack.Reader reader) {
      if (texture == null) {
         return null;
      }

      try {
         return reader.read(this.bytes(texture, downloads));
      } catch (IOException | RuntimeException e) {
         Uranium.LOGGER.warn("Could not read {}", texture.texturePath(), e);
         return null;
      }
   }

   private byte[] bytes(Texture texture, Path downloads) throws IOException {
      if (texture instanceof DownloadedTexture) {
         String path = texture.texturePath().getPath();
         String hash = path.substring(path.lastIndexOf(47) + 1);
         return Files.readAllBytes(downloads.resolve(hash.substring(0, 2)).resolve(hash));
      }

      try (InputStream stream = this.game.getResourceManager().open(texture.texturePath())) {
         return stream.readAllBytes();
      }
   }

   @Nullable Garment skin() {
      return this.pictures.skin;
   }

   @Nullable Garment cape() {
      return this.pictures.cape;
   }

   boolean isSlim() {
      return this.pictures.slim;
   }

   private record Pictures(@Nullable Garment skin, @Nullable Garment cape, boolean slim) {
   }
}
