package dev.uranium.client.mixin.chunks.upload_wait;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.locks.LockSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The buffer only empties once per frame, so checking again thousands of times in between just burns a core and a lock. */
@Mixin(targets = {
		"net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$CompileTask",
		"net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$ResortTransparencyTask"
})
abstract class SectionTaskWaitMixin {
	private static final long WAIT_NANOS = 200_000L;

	@WrapOperation(method = "doTask", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;onSpinWait()V"))
	private void uranium$waitForUpload(Operation<Void> original) {
		LockSupport.parkNanos(WAIT_NANOS);
	}
}
