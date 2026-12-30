package dev.uranium.client.mixin.chunks.task_queue;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.chunk.SectionTaskQueue;
import dev.uranium.compat.StandsInFor;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@StandsInFor("net.minecraft.client.renderer.chunk.SectionTaskDynamicQueue.*")
@Mixin(SectionRenderDispatcher.class)
abstract class SectionRenderDispatcherMixin {
	@WrapOperation(method = "<init>", at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/chunk/SectionTaskDynamicQueue;"))
	private SectionTaskDynamicQueue uranium$createQueue(Operation<SectionTaskDynamicQueue> original) {
		return new SectionTaskQueue();
	}
}
