package dev.uranium.client.mixin.terrain.moving_textures;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$FrameInfo")
interface FrameInfoAccessor {
   @Accessor("index")
   int uranium$index();

   @Accessor("time")
   int uranium$time();
}
