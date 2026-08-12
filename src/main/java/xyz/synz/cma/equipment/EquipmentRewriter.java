package xyz.synz.cma.equipment;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import xyz.synz.cma.config.CmaConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Swaps the hat in for viewers who have the pack.
 *
 * Dropping equippable to just {@code slot: head} (no asset_id) makes the client draw the item's own
 * model - which custom_model_data resolves to the hat - instead of the fitted armour layer.
 */
public final class EquipmentRewriter {
	private EquipmentRewriter() {
	}

	private static ItemStack upgradeIfEligible(final ItemStack stack) {
		if (!CmaConfig.isEligible(stack)) {
			return stack;
		}

		ItemStack upgraded = stack.copy();
		upgraded.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).build());
		return upgraded;
	}

	/**
	 * Strips the override back off, for stacks arriving from a client that was shown it.
	 * Setting the prototype value clears the patch entry, so the stack ends up untouched.
	 */
	public static void sanitizeIncoming(final ItemStack stack) {
		if (!CmaConfig.isEligible(stack)) {
			return;
		}

		Equippable current = stack.get(DataComponents.EQUIPPABLE);
		if (current == null || current.slot() != EquipmentSlot.HEAD || current.assetId().isPresent()) {
			return;
		}

		Equippable prototype = stack.getPrototype().get(DataComponents.EQUIPPABLE);
		if (prototype == null || prototype.assetId().isEmpty()) {
			return;
		}

		stack.set(DataComponents.EQUIPPABLE, prototype);
	}

	/** Someone else's gear, as seen by a viewer tracking them. */
	public static Packet<?> rewrite(final ClientboundSetEquipmentPacket packet) {
		List<Pair<EquipmentSlot, ItemStack>> original = packet.getSlots();
		List<Pair<EquipmentSlot, ItemStack>> rewritten = null;

		for (int i = 0; i < original.size(); i++) {
			Pair<EquipmentSlot, ItemStack> entry = original.get(i);
			if (entry.getFirst() != EquipmentSlot.HEAD) {
				continue;
			}

			ItemStack upgraded = upgradeIfEligible(entry.getSecond());
			if (upgraded == entry.getSecond()) {
				continue;
			}

			if (rewritten == null) {
				rewritten = new ArrayList<>(original);
			}
			rewritten.set(i, Pair.of(EquipmentSlot.HEAD, upgraded));
		}

		return rewritten == null ? packet : new ClientboundSetEquipmentPacket(packet.getEntity(), rewritten);
	}

	/**
	 * Your own head, for F5. Vanilla never sends you an equipment packet about yourself
	 */
	public static void pushSelfHeadEquipment(final ServerPlayer player, final ItemStack headItem) {
		ItemStack upgraded = upgradeIfEligible(headItem);
		if (upgraded == headItem) {
			return;
		}

		player.connection.send(new ClientboundSetEquipmentPacket(player.getId(), List.of(Pair.of(EquipmentSlot.HEAD, upgraded))));
	}

	/**
	 * First sight of someone (walking into range, logging in near them) arrives bundled with their
	 * spawn packets rather than on its own, so it needs unwrapping too.
	 */
	@SuppressWarnings("unchecked")
	public static Packet<?> rewriteBundle(final ClientboundBundlePacket bundle) {
		List<Packet<? super ClientGamePacketListener>> original = new ArrayList<>();
		bundle.subPackets().forEach(original::add);

		List<Packet<? super ClientGamePacketListener>> rewritten = null;
		for (int i = 0; i < original.size(); i++) {
			Packet<? super ClientGamePacketListener> sub = original.get(i);
			if (!(sub instanceof ClientboundSetEquipmentPacket equipmentPacket)) {
				continue;
			}

			Packet<?> upgraded = rewrite(equipmentPacket);
			if (upgraded == equipmentPacket) {
				continue;
			}

			if (rewritten == null) {
				rewritten = new ArrayList<>(original);
			}
			rewritten.set(i, (Packet<? super ClientGamePacketListener>) upgraded);
		}

		return rewritten == null ? bundle : new ClientboundBundlePacket(rewritten);
	}
}
