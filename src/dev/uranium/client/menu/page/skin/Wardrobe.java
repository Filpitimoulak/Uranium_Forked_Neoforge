package dev.uranium.client.menu.page.skin;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.uranium.Uranium;
import dev.uranium.client.menu.data.Closet;
import dev.uranium.client.menu.data.Mojang;
import dev.uranium.client.menu.data.Outfit;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.ClientAsset.ResourceTexture;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

public final class Wardrobe {
   private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("uranium");
   private static final String NAMELESS = "Imported";
   private static final Identifier URANIUM_CAPE = Identifier.fromNamespaceAndPath("uranium", "textures/cape/uranium.png");
   private static final Texture URANIUM_TEXTURE = new ResourceTexture(URANIUM_CAPE, URANIUM_CAPE);
   private static final Texture PLAIN_WINGS = new ResourceTexture(Identifier.withDefaultNamespace("entity/equipment/wings/elytra"));
   static final Rack SKINS = new Rack(new Closet(FOLDER.resolve("skins"), Closet.Shape.SKIN, "Imported"), Garment::skin);
   static final Rack CAPES = new Rack(new Closet(FOLDER.resolve("capes"), Closet.Shape.CAPE, "Imported"), Garment::cape);
   static final OfficialCapes OFFICIAL = new OfficialCapes(Wardrobe::update);
   static final RealAccount REAL = new RealAccount();
   private static final Outfit OUTFIT = Outfit.read(FOLDER.resolve("wardrobe.properties"));
   private static @Nullable Garment uraniumCape;
   private static @Nullable Mojang mojang;
   private static boolean changed = !OUTFIT.isAccount();
   private static @Nullable PlayerSkin account;
   private static @Nullable PlayerSkin look;

   private Wardrobe() {
   }

   public static PlayerSkin look(GameProfile profile, PlayerSkin original) {
      if (changed && RenderSystem.isOnRenderThread()) {
         LocalPlayer player = Minecraft.getInstance().player;
         if (player != null && player.getUUID().equals(profile.id())) {
            if (look == null || original != account) {
               account = original;
               look = dress(original);
            }

            return look;
         } else {
            return original;
         }
      } else {
         return original;
      }
   }

   private static PlayerSkin dress(PlayerSkin original) {
      Garment skin = wornSkin();
      boolean slim = slim() != null ? slim() : (skin != null ? skin.isSlim() : original.model() == PlayerModelType.SLIM);
      Texture cape = original.cape();
      Texture wings = original.elytra();
      switch (OUTFIT.cape().source()) {
         case ACCOUNT:
         default:
            break;
         case NONE:
            cape = null;
            break;
         case URANIUM:
            cape = URANIUM_TEXTURE;
            wings = wings == null ? PLAIN_WINGS : wings;
            break;
         case OFFICIAL:
         case IMPORTED:
            Garment garment = wornCape();
            if (garment != null) {
               cape = garment.texture();
               wings = garment.hasWings() ? cape : (wings == null ? PLAIN_WINGS : wings);
            }
      }

      return new PlayerSkin(skin == null ? original.body() : skin.texture(), cape, wings, slim ? PlayerModelType.SLIM : PlayerModelType.WIDE, original.secure());
   }

   static Mojang mojang() {
      if (mojang == null) {
         mojang = new Mojang(Mojang.Places.REAL, Minecraft.getInstance().getProxy());
      }

      return mojang;
   }

   static @Nullable Garment uraniumCape() {
      if (uraniumCape == null) {
         try (InputStream stream = Minecraft.getInstance().getResourceManager().open(URANIUM_CAPE)) {
            uraniumCape = Garment.cape(stream.readAllBytes());
         } catch (IOException e) {
            Uranium.LOGGER.warn("Could not read the Uranium cape", e);
         }
      }

      return uraniumCape;
   }

   static Outfit.Piece skin() {
      Outfit.Piece skin = OUTFIT.skin();
      return skin.source() == Outfit.Source.IMPORTED && SKINS.get(skin.name()) == null ? Outfit.Piece.ACCOUNT : skin;
   }

   static Outfit.Piece cape() {
      Outfit.Piece cape = OUTFIT.cape();
      return cape.source() == Outfit.Source.IMPORTED && CAPES.get(cape.name()) == null ? Outfit.Piece.ACCOUNT : cape;
   }

   static @Nullable Garment wornSkin() {
      Outfit.Piece skin = OUTFIT.skin();
      return skin.source() == Outfit.Source.IMPORTED ? SKINS.get(skin.name()) : null;
   }

   static @Nullable Garment wornCape() {
      Outfit.Piece cape = OUTFIT.cape();

      return switch (cape.source()) {
         case ACCOUNT, NONE -> null;
         case URANIUM -> uraniumCape();
         case OFFICIAL -> OFFICIAL.get(cape.name());
         case IMPORTED -> CAPES.get(cape.name());
      };
   }

   static @Nullable Boolean slim() {
      return skin().equals(OUTFIT.skin()) ? OUTFIT.slim() : null;
   }

   static void wearSkin(Outfit.Piece piece) {
      OUTFIT.wearSkin(piece);
      update();
   }

   static void wearCape(Outfit.Piece piece) {
      OUTFIT.wearCape(piece);
      update();
   }

   static void setSlim(@Nullable Boolean slim) {
      OUTFIT.setSlim(slim);
      update();
   }

   private static void update() {
      changed = !OUTFIT.isAccount();
      look = null;
   }

   public static String skinName() {
      Outfit.Piece skin = skin();
      return skin.source() == Outfit.Source.IMPORTED ? skin.name() : Minecraft.getInstance().getUser().getName();
   }
}
