package dev.uranium.client.mixin.core;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface OutlineAccessor {
   @Accessor("currentFrameRendersEntityOutline")
   boolean uranium$hasOutlines();
}
