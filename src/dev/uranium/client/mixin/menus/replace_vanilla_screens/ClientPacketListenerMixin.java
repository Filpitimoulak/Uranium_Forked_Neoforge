package dev.uranium.client.mixin.menus.replace_vanilla_screens;

import dev.uranium.client.menu.page.Page;
import dev.uranium.client.menu.page.pause.StatisticsPage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

/** The game only tells its own screen that the statistics have arrived. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "handleAwardStats", at = @At("TAIL"))
	private void uranium$statisticsHaveArrived(CallbackInfo info) {
		if (Page.in(Minecraft.getInstance().gui.screen()) instanceof StatisticsPage page) {
			page.refresh();
		}
	}
}
