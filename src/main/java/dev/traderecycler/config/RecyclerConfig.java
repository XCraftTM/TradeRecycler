package dev.traderecycler.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.traderecycler.TradeRecycler;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistente Einstellungen. Liegt als JSON unter {@code config/traderecycler.json}.
 */
public final class RecyclerConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final long SAVE_DEBOUNCE_MS = 1000L;

	/** Panel im Handels-GUI anzeigen. */
	public boolean panelEnabled = true;
	/** Panel nur zeigen, wenn der Haendler verzauberte Buecher anbietet (Bibliothekar). */
	public boolean onlyWithBookTrades = true;
	/**
	 * Panel ausblenden, sobald mit dem Villager gehandelt wurde.
	 *
	 * <p>Das Plugin verweigert das Cyclen dann ({@code villager.getVillagerExperience() > 0}),
	 * das Panel waere also nutzlos.
	 */
	public boolean hideWhenTraded = true;

	/** Panelbreite in Pixeln. */
	public int panelWidth = 160;
	/** Sichtbare Zeilen der Verzauberungsliste. */
	public int panelRows = 6;
	/** Fensterhoehe in Pixeln; 0 bedeutet: so hoch wie der Inhalt. */
	public int panelHeight = 0;

	/** true, wenn das Panel von Hand verschoben wurde. */
	public boolean customPosition = false;
	/** Panelposition relativ zur linken oberen Ecke des Handelsfensters. */
	public int panelOffsetX = 0;
	public int panelOffsetY = 0;

	/**
	 * Ein gesuchtes Ziel im Mehrfachmodus.
	 *
	 * @see #targets
	 */
	public static final class Target {
		public String id = "";
		public int level = 1;
		/** Eigene Preisspanne; {@code null} bedeutet: die allgemeine Spanne benutzen. */
		public Integer minPrice;
		public Integer maxPrice;

		@SuppressWarnings("unused") // von Gson benoetigt
		public Target() {
		}

		public Target(String id, int level) {
			this.id = id;
			this.level = level;
		}

		public Target(String id, int level, Integer minPrice, Integer maxPrice) {
			this.id = id;
			this.level = level;
			this.minPrice = minPrice;
			this.maxPrice = maxPrice;
		}

		/** Untergrenze dieses Ziels, sonst die allgemeine. */
		public int minPrice(RecyclerConfig config) {
			return minPrice != null ? minPrice : config.minPrice;
		}

		/** Obergrenze dieses Ziels, sonst die allgemeine. */
		public int maxPrice(RecyclerConfig config) {
			return maxPrice != null ? maxPrice : config.maxPrice;
		}
	}

	/** Mehrere Verzauberungen gleichzeitig suchen. */
	public boolean multiEnchantmentMode = false;
	/** Zielliste des Mehrfachmodus. */
	public List<Target> targets = new ArrayList<>();

	/** Gesuchte Verzauberung als Registry-ID, z.B. {@code minecraft:mending}. */
	public String enchantmentId = "minecraft:mending";
	/** Gesuchte Stufe. */
	public int level = 1;
	/** true = exakt diese Stufe, false = mindestens diese Stufe. */
	public boolean exactLevel = false;

	/** Minimaler Smaragdpreis (inklusive). */
	public int minPrice = 1;
	/** Maximaler Smaragdpreis (inklusive). */
	public int maxPrice = 64;
	/** Angebote ohne Smaragd-Kosten ignorieren. */
	public boolean requireEmeraldPrice = true;

	/** Zusaetzliche Pause zwischen zwei Cycles in Millisekunden (0 = so schnell wie der Server antwortet). */
	public int cycleDelayMs = 0;
	/** Nach so vielen Millisekunden ohne Serverantwort wird der Cycle erneut angefordert. */
	public int responseTimeoutMs = 1500;
	/** So viele Timeouts hintereinander beenden den Lauf. */
	public int maxTimeouts = 5;
	/** Maximale Anzahl Cycles pro Lauf (0 = unbegrenzt). */
	public int maxCycles = 0;

	/**
	 * Inventarslot (0-35), auf dem der Offhand-Tausch-Klick ausgefuehrt wird.
	 * {@code -1} waehlt automatisch einen leeren Slot.
	 */
	public int swapSlot = -1;

	/** Ton bei Treffer abspielen. */
	public boolean soundOnMatch = true;
	/** Trefferinfo in den Chat schreiben. */
	public boolean chatOnMatch = true;
	private transient boolean dirty;
	private transient long dirtySince;

	public static RecyclerConfig load() {
		Path path = path();

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				RecyclerConfig loaded = GSON.fromJson(reader, RecyclerConfig.class);

				if (loaded != null) {
					loaded.clamp();
					return loaded;
				}
			} catch (Exception e) {
				TradeRecycler.LOGGER.warn("Konfiguration konnte nicht gelesen werden, nutze Standardwerte", e);
			}
		}

		RecyclerConfig fresh = new RecyclerConfig();
		fresh.save();
		return fresh;
	}

	/** Markiert die Konfiguration als geaendert; gespeichert wird gebuendelt im Client-Tick. */
	public void markDirty() {
		if (!dirty) {
			dirty = true;
			dirtySince = System.currentTimeMillis();
		}
	}

	public void saveIfDirty() {
		if (dirty && System.currentTimeMillis() - dirtySince >= SAVE_DEBOUNCE_MS) {
			save();
		}
	}

	public void save() {
		dirty = false;
		clamp();
		Path path = path();

		Path tmp = path.resolveSibling(path.getFileName() + ".tmp");

		try {
			Path parent = path.getParent();

			if (parent != null) {
				Files.createDirectories(parent);
			}

			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}

			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			try {
				Files.deleteIfExists(tmp);
			} catch (IOException ignored) {
				// Best-effort cleanup of the temporary file.
			}

			TradeRecycler.LOGGER.warn("Konfiguration konnte nicht gespeichert werden", e);
		}
	}

	private void clamp() {
		level = Math.max(1, Math.min(255, level));
		minPrice = Math.max(0, Math.min(64, minPrice));
		maxPrice = Math.max(0, Math.min(64, maxPrice));
		cycleDelayMs = Math.max(0, Math.min(10_000, cycleDelayMs));
		responseTimeoutMs = Math.max(100, Math.min(30_000, responseTimeoutMs));
		maxTimeouts = Math.max(1, Math.min(100, maxTimeouts));
		maxCycles = Math.max(0, maxCycles);
		swapSlot = swapSlot < 0 ? -1 : Math.min(35, swapSlot);
		panelWidth = Math.max(92, Math.min(260, panelWidth));
		panelRows = Math.max(3, Math.min(14, panelRows));
		panelHeight = panelHeight <= 0 ? 0 : Math.max(64, Math.min(400, panelHeight));

		if (enchantmentId == null) {
			enchantmentId = "";
		}

		if (targets == null) {
			targets = new ArrayList<>();
		}

		targets.removeIf(target -> target == null || target.id == null || target.id.isBlank());
		targets.forEach(target -> {
			target.level = Math.max(1, Math.min(255, target.level));

			if (target.minPrice != null) {
				target.minPrice = Math.max(0, Math.min(64, target.minPrice));
			}

			if (target.maxPrice != null) {
				target.maxPrice = Math.max(0, Math.min(64, target.maxPrice));
			}
		});
	}

	// ------------------------------------------------------------------ Zielliste

	/** Die aktuell gesuchten Ziele - je nach Modus die Liste oder die Einzelauswahl. */
	public List<Target> activeTargets() {
		if (multiEnchantmentMode) {
			return targets;
		}

		return enchantmentId == null || enchantmentId.isBlank()
				? List.of()
				: List.of(new Target(enchantmentId, level));
	}

	/**
	 * Fuegt ein Ziel mit eigener Preisspanne hinzu.
	 *
	 * <p>Steht die Verzauberung mit derselben Stufe schon in der Liste, wird nur deren Preisspanne
	 * aktualisiert - so laesst sich ein Eintrag ueber den Hinzufuegen-Knopf korrigieren.
	 *
	 * @return false, wenn keine Verzauberung gewaehlt ist
	 */
	public boolean addTarget(String id, int targetLevel, int targetMinPrice, int targetMaxPrice) {
		if (id == null || id.isBlank()) {
			return false;
		}

		for (Target target : targets) {
			if (id.equals(target.id) && target.level == targetLevel) {
				target.minPrice = targetMinPrice;
				target.maxPrice = targetMaxPrice;
				markDirty();
				return true;
			}
		}

		targets.add(new Target(id, targetLevel, targetMinPrice, targetMaxPrice));
		markDirty();
		return true;
	}

	public void removeTarget(int index) {
		if (index >= 0 && index < targets.size()) {
			targets.remove(index);
			markDirty();
		}
	}

	public void clearTargets() {
		if (!targets.isEmpty()) {
			targets.clear();
			markDirty();
		}
	}

	/** Setzt Position und Groesse des Panels auf die Standardwerte zurueck. */
	public void resetPanelPosition() {
		customPosition = false;
		panelOffsetX = 0;
		panelOffsetY = 0;
		panelWidth = 160;
		panelRows = 6;
		panelHeight = 0;
		markDirty();
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(TradeRecycler.MOD_ID + ".json");
	}
}
