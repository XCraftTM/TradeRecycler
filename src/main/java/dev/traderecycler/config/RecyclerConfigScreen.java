package dev.traderecycler.config;

import dev.traderecycler.TradeRecycler;
import dev.traderecycler.gui.RecyclerPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Einstellungsbildschirm, erreichbar ueber Mod Menu.
 *
 * <p>Baut auf {@link OptionsSubScreen} auf, sieht damit aus wie die Vanilla-Optionen und bringt
 * Scrollen, Tooltips und den Fertig-Knopf ohne Zusatzbibliothek mit. Die Einstellungen sind wie in
 * den Vanilla-Videooptionen in Abschnitte mit Ueberschriften gegliedert.
 */
public class RecyclerConfigScreen extends OptionsSubScreen {
	private final RecyclerConfig config = TradeRecycler.config();

	public RecyclerConfigScreen(Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.translatable("traderecycler.config.title"));
	}

	/**
	 * Jede Option nimmt eine ganze Zeile ein.
	 *
	 * <p>In der zweispaltigen Vanilla-Anordnung bleibt pro Knopf nur die halbe Breite - dort werden
	 * Beschriftungen wie "Inventarslot fuer den Klick: automatisch" abgeschnitten.
	 */
	@Override
	protected void addOptions() {
		list.addHeader(category("panel"));
		list.addBig(bool("panel_enabled", config.panelEnabled, value -> config.panelEnabled = value));
		list.addBig(bool("only_books", config.onlyWithBookTrades, value -> config.onlyWithBookTrades = value));
		list.addBig(bool("hide_when_traded", config.hideWhenTraded, value -> config.hideWhenTraded = value));
		list.addBig(number("panel_width", RecyclerPanel.MIN_WIDTH, RecyclerPanel.MAX_WIDTH,
				config.panelWidth, value -> config.panelWidth = value));
		list.addBig(number("panel_rows", RecyclerPanel.MIN_ROWS, RecyclerPanel.MAX_ROWS,
				config.panelRows, value -> config.panelRows = value));
		list.addBig(special("panel_height", 0, 400, config.panelHeight, value -> config.panelHeight = value,
				0, "traderecycler.config.automatic"));
		list.addBig(Button.builder(Component.translatable("traderecycler.config.reset_position"),
				button -> config.resetPanelPosition()).build());

		list.addHeader(category("search"));
		list.addBig(bool("multi_mode", config.multiEnchantmentMode,
				value -> config.multiEnchantmentMode = value));
		list.addBig(bool("require_emeralds", config.requireEmeraldPrice,
				value -> config.requireEmeraldPrice = value));
		list.addBig(Button.builder(Component.translatable("traderecycler.config.clear_targets"),
				button -> config.clearTargets()).build());

		list.addHeader(category("cycling"));
		list.addBig(number("cycle_delay", 0, 500, config.cycleDelayMs,
				value -> config.cycleDelayMs = value));
		list.addBig(number("response_timeout", 200, 5000, config.responseTimeoutMs,
				value -> config.responseTimeoutMs = value));
		list.addBig(number("max_timeouts", 1, 20, config.maxTimeouts,
				value -> config.maxTimeouts = value));
		list.addBig(special("max_cycles", 0, 1000, config.maxCycles, value -> config.maxCycles = value,
				0, "traderecycler.config.unlimited"));
		list.addBig(special("swap_slot", -1, 35, config.swapSlot, value -> config.swapSlot = value,
				-1, "traderecycler.config.automatic"));

		list.addHeader(category("feedback"));
		list.addBig(bool("sound_on_match", config.soundOnMatch, value -> config.soundOnMatch = value));
		list.addBig(bool("chat_on_match", config.chatOnMatch, value -> config.chatOnMatch = value));
	}

	@Override
	public void removed() {
		config.save();
		super.removed();
	}

	// ------------------------------------------------------------------ Bausteine

	private static Component category(String key) {
		return Component.translatable("traderecycler.config.category." + key);
	}

	private OptionInstance<Boolean> bool(String key, boolean value, Consumer<Boolean> setter) {
		return OptionInstance.createBoolean(
				"traderecycler.config." + key,
				OptionInstance.cachedConstantTooltip(Component.translatable("traderecycler.config." + key + ".tooltip")),
				value,
				newValue -> {
					setter.accept(newValue);
					config.markDirty();
				});
	}

	private OptionInstance<Integer> number(String key, int min, int max, int value, IntConsumer setter) {
		return slider(key, min, max, value, setter,
				(caption, current) -> CommonComponents.optionNameValue(caption,
						Component.literal(String.valueOf(current))));
	}

	/** Regler, bei dem ein bestimmter Wert einen Sondertext bekommt (z.B. 0 = unbegrenzt). */
	private OptionInstance<Integer> special(String key, int min, int max, int value, IntConsumer setter,
			int specialValue, String specialKey) {
		return slider(key, min, max, value, setter,
				(caption, current) -> CommonComponents.optionNameValue(caption,
						current == specialValue
								? Component.translatable(specialKey)
								: Component.literal(String.valueOf(current))));
	}

	private OptionInstance<Integer> slider(String key, int min, int max, int value, IntConsumer setter,
			OptionInstance.CaptionBasedToString<Integer> toString) {
		return new OptionInstance<>(
				"traderecycler.config." + key,
				OptionInstance.cachedConstantTooltip(Component.translatable("traderecycler.config." + key + ".tooltip")),
				toString,
				new OptionInstance.IntRange(min, max),
				value,
				newValue -> {
					setter.accept(newValue);
					config.markDirty();
				});
	}
}
