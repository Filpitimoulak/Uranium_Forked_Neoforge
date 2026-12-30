package dev.uranium.client.mixin.terrain.buffer_views;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import dev.uranium.client.terrain.BufferViews;
import java.util.Arrays;
import org.lwjgl.vulkan.VK12;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanGpuBuffer.Direct.class)
abstract class DirectBufferMixin implements BufferViews {
	@Unique
	private static final long[] URANIUM$NONE = {};
	@Shadow
	@Final
	protected VulkanDevice device;
	/** Offset, length, format and the view itself, one after the other. Hardly any buffer has more than one view. */
	@Unique
	private long[] uranium$views = URANIUM$NONE;

	@Override
	public long uranium$view(long offset, long length, int format) {
		long[] views = this.uranium$views;
		for (int i = 0; i < views.length; i += 4) {
			if (views[i] == offset && views[i + 1] == length && views[i + 2] == format) {
				return views[i + 3];
			}
		}

		return 0;
	}

	@Override
	public boolean uranium$keepView(long offset, long length, int format, long view) {
		long[] views = this.uranium$views;
		if (views.length >= MOST * 4) {
			return false;
		}

		long[] more = Arrays.copyOf(views, views.length + 4);
		more[views.length] = offset;
		more[views.length + 1] = length;
		more[views.length + 2] = format;
		more[views.length + 3] = view;
		this.uranium$views = more;
		return true;
	}

	/** The game only gets here once the graphics card is done with the buffer. */
	@Inject(method = "destroy", at = @At("HEAD"))
	private void uranium$destroyViews(CallbackInfo ci) {
		for (int i = 0; i < this.uranium$views.length; i += 4) {
			VK12.vkDestroyBufferView(this.device.vkDevice(), this.uranium$views[i + 3], null);
		}

		this.uranium$views = URANIUM$NONE;
	}
}
