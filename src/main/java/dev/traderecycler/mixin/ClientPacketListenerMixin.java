package dev.traderecycler.mixin;

import dev.traderecycler.cycle.TradeCycler;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Meldet neue Handelsangebote an den Cycler. Der Injektionspunkt liegt hinter dem
 * Vanilla-Update des Menues, damit GUI und Scan denselben Stand sehen.
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Inject(method = "handleMerchantOffers", at = @At("RETURN"))
	private void traderecycler$onMerchantOffers(ClientboundMerchantOffersPacket packet, CallbackInfo ci) {
		TradeCycler.INSTANCE.onMerchantOffers(packet);
	}
}
