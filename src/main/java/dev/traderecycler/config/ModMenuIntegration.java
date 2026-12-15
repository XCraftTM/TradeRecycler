package dev.traderecycler.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Bindet den Einstellungsbildschirm in Mod Menu ein.
 *
 * <p>Diese Klasse wird nur geladen, wenn Mod Menu installiert ist - der Einstiegspunkt
 * {@code modmenu} wird ausschliesslich von Mod Menu selbst abgefragt. Ohne Mod Menu laeuft die Mod
 * unveraendert weiter, die Konfiguration liegt dann als JSON-Datei vor.
 */
public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return RecyclerConfigScreen::new;
	}
}
