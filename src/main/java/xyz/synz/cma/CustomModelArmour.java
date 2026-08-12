package xyz.synz.cma;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import xyz.synz.cma.command.CmaCommand;
import xyz.synz.cma.config.CmaConfig;
import xyz.synz.cma.pack.PackStatusTracker;

public class CustomModelArmour implements ModInitializer {
	public static final String MOD_ID = "custom-model-armour";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		CmaConfig.load();
		CmaCommand.register();

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			boolean hasPack = PackStatusTracker.hasPack(player.getUUID());
			LOGGER.info("{} joined; resource pack status: {}", player.getGameProfile().name(), hasPack ? "loaded" : "not loaded");
		});
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
