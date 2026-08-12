package xyz.synz.cma.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.synz.cma.equipment.EquipmentRefresher;
import xyz.synz.cma.pack.PackStatusTracker;

/**
 * Records pack status as the reply comes in, and clears it on disconnect.
 *
 * Hooks the shared base method rather than the config-phase one, since a pack can also be sent
 * after someone's already in the world.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class PackStatusMixin {

	@Shadow
	protected abstract GameProfile playerProfile();

	@Inject(method = "handleResourcePackResponse", at = @At("TAIL"))
	private void cma$onResourcePackResponse(final ServerboundResourcePackPacket packet, final CallbackInfo ci) {
		GameProfile profile = this.playerProfile();
		PackStatusTracker.record(profile.id(), profile.name(), packet.action());

		if ((Object) this instanceof ServerGamePacketListenerImpl impl
			&& impl.player != null
			&& packet.action() == ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED) {
			EquipmentRefresher.refresh(impl.player);
		}
	}

	@Inject(method = "onDisconnect", at = @At("HEAD"))
	private void cma$onDisconnect(final DisconnectionDetails details, final CallbackInfo ci) {
		PackStatusTracker.clear(this.playerProfile().id());
	}
}
