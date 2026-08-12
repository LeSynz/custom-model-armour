package xyz.synz.cma.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import xyz.synz.cma.config.CmaConfig;
import xyz.synz.cma.equipment.EquipmentRefresher;

import java.util.List;

/**
 * /cma refresh is open to everyone. it only resends packets to the caller, and it's the fix
 * when someone's stuck seeing plain helmets. set and reload are op-gated.
 */
public final class CmaCommand {
	private CmaCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(
				Commands.literal("cma")
					.then(Commands.literal("set")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.argument("modelData", IntegerArgumentType.integer()).executes(CmaCommand::setModelData)))
					.then(Commands.literal("reload")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(CmaCommand::reload))
					.then(Commands.literal("refresh").executes(CmaCommand::refresh))
			)
		);
	}

	/** Sets custom_model_data on the held item. */
	private static int setModelData(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		ItemStack held = player.getMainHandItem();
		if (held.isEmpty()) {
			context.getSource().sendFailure(Component.literal("You need to hold an item to run this command."));
			return 0;
		}

		int value = IntegerArgumentType.getInteger(context, "modelData");
		held.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) value), List.of(), List.of(), List.of()));

		boolean eligible = CmaConfig.isEligible(held);
		context.getSource().sendSuccess(
			() -> Component.literal("Set custom_model_data to " + value
				+ (eligible ? " (recognised as a hat)" : " (not a hat value in the pack - worn model will stay vanilla)")),
			false
		);
		return 1;
	}

	/** For when pack status lands late and someone's stuck seeing plain helmets. */
	private static int refresh(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		EquipmentRefresher.refresh(player);
		context.getSource().sendSuccess(() -> Component.literal("Refreshed armour for everyone you can see."), false);
		return 1;
	}

	/** Re-reads config and pack, so adding hats doesn't need a restart. */
	private static int reload(final CommandContext<CommandSourceStack> context) {
		String summary = CmaConfig.load();
		context.getSource().sendSuccess(() -> Component.literal("Reloaded: " + summary), true);
		return 1;
	}
}
