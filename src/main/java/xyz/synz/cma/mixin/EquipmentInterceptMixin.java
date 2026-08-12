package xyz.synz.cma.mixin;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.InventoryMenu;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.synz.cma.equipment.EquipmentRewriter;
import xyz.synz.cma.pack.PackStatusTracker;

/**
 * Rewrites gear packets on their way out, per recipient.
 *
 * the rewrite has to happen at send(), where `this` is the recipient's own connection.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class EquipmentInterceptMixin {

	@ModifyVariable(
		method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
		at = @At("HEAD"),
		argsOnly = true
	)
	private Packet<?> cma$rewriteOutgoingEquipment(final Packet<?> packet) {
		if (!((Object) this instanceof ServerGamePacketListenerImpl viewerConnection) || viewerConnection.player == null) {
			return packet;
		}

		if (!PackStatusTracker.hasPack(viewerConnection.player.getUUID())) {
			return packet;
		}

		if (packet instanceof ClientboundSetEquipmentPacket equipmentPacket) {
			return EquipmentRewriter.rewrite(equipmentPacket);
		}

		// First sight of someone comes bundled with their spawn packets.
		if (packet instanceof ClientboundBundlePacket bundlePacket) {
			return EquipmentRewriter.rewriteBundle(bundlePacket);
		}

		return packet;
	}

	/**
	 * Uses the wearer's inventory sync as a cue to send them the hat, without touching the sync
	 * itself. editing it would write the override into the real item.
	 *
	 * TAIL matters: both packets update the same client-side state, so the real one going out
	 * second would just undo it.
	 */
	@Inject(
		method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
		at = @At("TAIL")
	)
	private void cma$pushSelfHeadAfterInventorySync(final Packet<?> packet, final @Nullable ChannelFutureListener listener, final CallbackInfo ci) {
		if (!((Object) this instanceof ServerGamePacketListenerImpl viewerConnection) || viewerConnection.player == null) {
			return;
		}

		if (!PackStatusTracker.hasPack(viewerConnection.player.getUUID())) {
			return;
		}

		if (packet instanceof ClientboundContainerSetSlotPacket slotPacket
			&& slotPacket.getContainerId() == InventoryMenu.CONTAINER_ID
			&& slotPacket.getSlot() == InventoryMenu.ARMOR_SLOT_START) {
			EquipmentRewriter.pushSelfHeadEquipment(viewerConnection.player, slotPacket.getItem());
		} else if (packet instanceof ClientboundContainerSetContentPacket contentPacket
			&& contentPacket.containerId() == InventoryMenu.CONTAINER_ID
			&& contentPacket.items().size() > InventoryMenu.ARMOR_SLOT_START) {
			EquipmentRewriter.pushSelfHeadEquipment(viewerConnection.player, contentPacket.items().get(InventoryMenu.ARMOR_SLOT_START));
		}
	}
}
