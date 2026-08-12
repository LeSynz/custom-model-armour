package xyz.synz.cma.pack;

import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import xyz.synz.cma.CustomModelArmour;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who has the pack. Only SUCCESSFULLY_LOADED counts as yes; declined, failed and "haven't heard
 * yet" all count as no, so anything unexpected leaves people seeing ordinary armour.
 */
public final class PackStatusTracker {
	private static final Map<UUID, Boolean> STATUS = new ConcurrentHashMap<>();

	private PackStatusTracker() {
	}

	public static void record(final UUID playerId, final String playerName, final ServerboundResourcePackPacket.Action action) {
		if (!action.isTerminal()) {
			return;
		}

		boolean loaded = action == ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED;
		Boolean previous = STATUS.put(playerId, loaded);
		if (previous == null || previous != loaded) {
			CustomModelArmour.LOGGER.info("{} resource pack status: {} ({})", playerName, loaded ? "loaded" : "not loaded", action);
		}
	}

	public static boolean hasPack(final UUID playerId) {
		return STATUS.getOrDefault(playerId, false);
	}

	public static void clear(final UUID playerId) {
		STATUS.remove(playerId);
	}
}
