package dev.uranium.client.mixin.terrain.next_chunk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Most sections are empty or were never built. There is nothing to give back then, so there is no need to wait for the threads that build chunks. */
@Mixin(RenderSection.class)
abstract class RenderSectionMixin {
	@Unique
	private static boolean uranium$hasSomething(SectionMesh mesh) {
		return mesh != CompiledSectionMesh.UNCOMPILED && mesh != CompiledSectionMesh.EMPTY;
	}

	@WrapWithCondition(method = "reset", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/ReentrantLock;lock()V"))
	private boolean uranium$lockOnlyIfNeeded(ReentrantLock lock, @Local SectionMesh mesh) {
		return uranium$hasSomething(mesh);
	}

	@WrapWithCondition(method = "reset", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;releaseSectionMesh(Lnet/minecraft/client/renderer/chunk/SectionMesh;)V"))
	private boolean uranium$releaseOnlyIfNeeded(RenderSection section, SectionMesh mesh) {
		return uranium$hasSomething(mesh);
	}

	@WrapWithCondition(method = "reset", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/ReentrantLock;unlock()V"))
	private boolean uranium$unlockOnlyIfLocked(ReentrantLock lock, @Local SectionMesh mesh) {
		return uranium$hasSomething(mesh);
	}
}
