package dev.uranium.developer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.server.level.ServerPlayer;

/**
 * The command /flyspeed: how fast the player flies, as a multiple of the usual speed. It only changes a number that the game has anyway
 * and saves with the player. Who may use /gamemode may use this, and only who can fly notices it.
 */
public final class FlySpeed {
	public static final float LEAST = 0.1F;
	public static final float MOST = 1000;
	/** What the game starts with. */
	public static final float USUAL = 0.05F;
	/** Of a player who flies and does not sprint. */
	private static final double BLOCKS_PER_SECOND = 10.92;

	private FlySpeed() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("flyspeed")
				.requires(Commands.hasPermission(GameModeCommand.PERMISSION_CHECK))
				.executes(context -> tell(context.getSource()))
				.then(Commands.literal("reset").executes(context -> set(context.getSource(), 1)))
				.then(Commands.argument("times", FloatArgument.floatArg(LEAST, MOST)).executes(context -> set(context.getSource(), FloatArgument.getFloat(context, "times")))));
	}

	public static float times(ServerPlayer player) {
		return player.getAbilities().getFlyingSpeed() / USUAL;
	}

	/** Has to be called by the thread of the server. */
	public static void set(ServerPlayer player, float times) {
		player.getAbilities().setFlyingSpeed(Math.clamp(times, LEAST, MOST) * USUAL);
		player.onUpdateAbilities();
	}

	private static int set(CommandSourceStack source, float times) throws CommandSyntaxException {
		set(source.getPlayerOrException(), times);
		return tell(source);
	}

	private static int tell(CommandSourceStack source) throws CommandSyntaxException {
		float times = times(source.getPlayerOrException());
		source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, times == 1 ? "You fly as fast as usual, %2$,.0f blocks per second" : "You fly %s times as fast as usual, %,.0f blocks per second", plain(times), times * BLOCKS_PER_SECOND)), false);
		return Math.max(1, Math.round(times));
	}

	private static String plain(float times) {
		return times == Math.round(times) ? String.valueOf(Math.round(times)) : String.format(Locale.ROOT, "%.1f", times);
	}
}
