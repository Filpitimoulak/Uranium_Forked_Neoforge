package dev.uranium.client.vulkan;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import org.jspecify.annotations.Nullable;

/** The encoder with view.joined_passes. */
public interface OpenPass {
   /** The pass that is finished for the game but still open for the card. */
   @Nullable RenderPassDescriptor uranium$openPass();
}
