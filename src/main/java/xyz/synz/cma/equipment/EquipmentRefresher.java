package xyz.synz.cma.equipment;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Resends everyone's gear to one viewer, plus their own head.
 *
 * Pack status usually lands after they've already seen people, so without this they'd stare at
 * plain helmets until something happened to force a fresh packet.
 */
public final class EquipmentRefresher {
	private EquipmentRefresher() {
	}

	public static void refresh(final ServerPlayer viewer) {
		for (ServerPlayer other : viewer.level().players()) {
			if (other == viewer) {
				continue;
			}

			List<Pair<EquipmentSlot, ItemStack>> slots = new ArrayList<>();
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				ItemStack stack = other.getItemBySlot(slot);
				if (!stack.isEmpty()) {
					slots.add(Pair.of(slot, stack.copy()));
				}
			}

			if (!slots.isEmpty()) {
				viewer.connection.send(new ClientboundSetEquipmentPacket(other.getId(), slots));
			}
		}

		ItemStack ownHead = viewer.getItemBySlot(EquipmentSlot.HEAD);
		if (!ownHead.isEmpty()) {
			EquipmentRewriter.pushSelfHeadEquipment(viewer, ownHead);
		}
	}
}
