package dev.uranium.mixin.view.developer;

import com.mojang.brigadier.CommandDispatcher;
import dev.uranium.developer.FlySpeed;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class CommandsMixin {
	@Inject(method = "registerVanillaCommands", at = @At("TAIL"))
	private static void uranium$addFlySpeed(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
		FlySpeed.register(dispatcher);
	}
}
