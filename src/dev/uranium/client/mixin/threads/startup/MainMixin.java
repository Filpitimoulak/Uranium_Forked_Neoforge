package dev.uranium.client.mixin.threads.startup;

import com.mojang.datafixers.DSL.TypeReference;
import dev.uranium.thread.Startup;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Main.class)
abstract class MainMixin {
	@Redirect(
			method = "main",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/datafix/DataFixers;optimize(Ljava/util/Set;)Ljava/util/concurrent/CompletableFuture;")
	)
	private static CompletableFuture<?> uranium$buildDataFixersInBackground(Set<TypeReference> types) {
		return Startup.optimizeDataFixers(types);
	}
}
