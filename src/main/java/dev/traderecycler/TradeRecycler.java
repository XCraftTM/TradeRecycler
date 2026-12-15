package dev.traderecycler;

import dev.traderecycler.config.RecyclerConfig;
import dev.traderecycler.cycle.TradeCycler;
import dev.traderecycler.gui.RecyclerPanel;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-seitiger Einstiegspunkt.
 *
 * <p>Der Mod haengt ein Konfigurationspanel links neben das Villager-Handels-GUI und
 * automatisiert das serverseitige "Cyclen" (Neuwuerfeln der Angebote), das auf dem
 * Zielserver durch das Offhand-Tausch-Paket (Standardtaste F) ausgeloest wird.
 */
@Environment(EnvType.CLIENT)
public final class TradeRecycler implements ClientModInitializer {
	public static final String MOD_ID = "traderecycler";
	public static final Logger LOGGER = LoggerFactory.getLogger("TradeRecycler");

	private static RecyclerConfig config = new RecyclerConfig();

	public static RecyclerConfig config() {
		return config;
	}

	@Override
	public void onInitializeClient() {
		config = RecyclerConfig.load();

		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof MerchantScreen merchant) {
				RecyclerPanel.attach(merchant);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			TradeCycler.INSTANCE.tick();

			RecyclerPanel.sessionTick(client.gui.screen() instanceof MerchantScreen);

			config.saveIfDirty();
		});

		LOGGER.info("TradeRecycler geladen / loaded");
	}
}
