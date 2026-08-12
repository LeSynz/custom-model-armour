package xyz.synz.cma.mixin;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.synz.cma.equipment.EquipmentRewriter;

/**
 * Stops the hat override getting saved onto the real item.
 *
 * In creative the client is trusted about slot contents, so
 * it hands the override straight back and the server writes it in.
 *
 * Scrubbed at HEAD so the slot write, the remote slot record and the broadcast all agree. Survival
 * doesn't need this; nothing client-supplied gets written there.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeSlotGuardMixin {

	@Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"))
	private void cma$stripSelfViewOverride(final ServerboundSetCreativeModeSlotPacket packet, final CallbackInfo ci) {
		EquipmentRewriter.sanitizeIncoming(packet.itemStack());
	}
}
