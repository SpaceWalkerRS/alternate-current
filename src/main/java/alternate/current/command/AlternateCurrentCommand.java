package alternate.current.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import alternate.current.AlternateCurrentMod;
import alternate.current.interfaces.mixin.IServerLevel;
import alternate.current.util.profiler.ProfilerResults;
import alternate.current.wire.UpdateOrder;
import alternate.current.wire.WireHandler;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

public class AlternateCurrentCommand {

	private static final DynamicCommandExceptionType NO_SUCH_UPDATE_ORDER = new DynamicCommandExceptionType(value -> Component.literal("no such update order: " + value));

	private static final String[] UPDATE_ORDERS;

	static {
		UpdateOrder[] updateOrders = UpdateOrder.values();
		UPDATE_ORDERS = new String[updateOrders.length];

		for (int i = 0; i < updateOrders.length; i++) {
			UPDATE_ORDERS[i] = updateOrders[i].id();
		}
	}

	private static final SuggestionProvider<CommandSourceStack> UPDATE_ORDER_SUGGESTIONS = SuggestionProviders.serverOnly((_, _, builder) -> SuggestionContext.suggest(UPDATE_ORDERS, builder));

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> builder = Commands.
			literal("alternatecurrent").
			requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_MODERATORS)).
			executes(context -> queryEnabled(context.getSource())).
			then(Commands.
				literal("on").
				executes(context -> setEnabled(context.getSource(), true))).
			then(Commands.
				literal("off").
				executes(context -> setEnabled(context.getSource(), false))).
			then(Commands.
				literal("updateOrder").
				executes(context -> queryUpdateOrder(context.getSource())).
				then(Commands.
					argument("updateOrder", StringArgument.word()).
					suggests(UPDATE_ORDER_SUGGESTIONS).
					executes(context -> setUpdateOrder(context.getSource(), parseUpdateOrder(context, "updateOrder")))));

		if (AlternateCurrentMod.DEBUG) {
			builder.then(Commands.
				literal("resetProfiler").
				executes(context -> resetProfiler(context.getSource())));
		}

		dispatcher.register(builder);
	}

	private static UpdateOrder parseUpdateOrder(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
		String value = StringArgument.getString(context, name);

		try {
			return UpdateOrder.byId(value);
		} catch (Exception e) {
			throw NO_SUCH_UPDATE_ORDER.create(name);
		}
	}

	private static int queryEnabled(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		WireHandler wireHandler = ((IServerLevel) level).alternate_current$getWireHandler();

		String state = wireHandler.getConfig().getEnabled() ? "enabled" : "disabled";
		source.sendSuccess(() -> Component.literal(String.format("Alternate Current is currently %s", state)), false);

		return Command.SINGLE_SUCCESS;
	}

	private static int setEnabled(CommandSourceStack source, boolean on) {
		ServerLevel level = source.getLevel();
		WireHandler wireHandler = ((IServerLevel) level).alternate_current$getWireHandler();

		wireHandler.getConfig().setEnabled(on);

		String state = wireHandler.getConfig().getEnabled() ? "enabled" : "disabled";
		source.sendSuccess(() -> Component.literal(String.format("Alternate Current has been %s!", state)), true);

		return Command.SINGLE_SUCCESS;
	}

	private static int queryUpdateOrder(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		WireHandler wireHandler = ((IServerLevel) level).alternate_current$getWireHandler();

		String value = wireHandler.getConfig().getUpdateOrder().id();
		source.sendSuccess(() -> Component.literal(String.format("Update order is currently %s", value)), false);

		return Command.SINGLE_SUCCESS;
	}

	private static int setUpdateOrder(CommandSourceStack source, UpdateOrder updateOrder) {
		ServerLevel level = source.getLevel();
		WireHandler wireHandler = ((IServerLevel) level).alternate_current$getWireHandler();

		wireHandler.getConfig().setUpdateOrder(updateOrder);

		String value = wireHandler.getConfig().getUpdateOrder().id();
		source.sendSuccess(() -> Component.literal(String.format("update order has been set to %s!", value)), true);

		return Command.SINGLE_SUCCESS;
	}

	private static int resetProfiler(CommandSourceStack source) {
		source.sendSuccess(() -> Component.literal("profiler results have been cleared!"), true);

		ProfilerResults.log();
		ProfilerResults.clear();

		return Command.SINGLE_SUCCESS;
	}
}
