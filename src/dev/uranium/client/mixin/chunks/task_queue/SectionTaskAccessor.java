package dev.uranium.client.mixin.chunks.task_queue;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SectionRenderDispatcher.RenderSection.SectionTask.class)
public interface SectionTaskAccessor {
	@Accessor("isCancelled")
	boolean uranium$isCancelled();
}
