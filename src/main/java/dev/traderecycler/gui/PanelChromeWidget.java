package dev.traderecycler.gui;

import dev.traderecycler.config.RecyclerConfig;
import dev.traderecycler.cycle.TradeCycler;
import dev.traderecycler.cycle.TradeMatch;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Zeichnet Hintergrund, Beschriftungen und Statusanzeige des Panels.
 *
 * <p>Angeklickt werden koennen nur die Titelzeile und die Ecke unten rechts -
 * {@link #isMouseOver(double, double)} deckt bewusst nur diese beiden Flaechen ab, damit das Widget
 * keine Klicks der darueberliegenden Bedienelemente abfaengt. An der Titelzeile wird das Panel
 * verschoben, an der Ecke in der Groesse gezogen. Alle Texte werden auf die Panelbreite gekuerzt,
 * damit bei schmalem Panel nichts ueber den Rand laeuft.
 */
final class PanelChromeWidget extends AbstractWidget {
	private final RecyclerPanel panel;
	private boolean resizing;
	private boolean scrollingBody;

	PanelChromeWidget(RecyclerPanel panel) {
		super(panel.x, panel.y, panel.width, panel.height,
				Component.translatable("traderecycler.panel.title"));
		this.panel = panel;
	}

	/** Anklickbar sind nur Titelzeile, Groessen-Anfasser und die Leiste des Panelkoerpers. */
	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return this.active && this.visible
				&& (onTitle(mouseX, mouseY) || onGrip(mouseX, mouseY) || onBodyBar(mouseX, mouseY));
	}

	/**
	 * Die Leiste liegt im rechten Rand, wo kein Bedienelement sitzt - und endet oberhalb des
	 * Anfassers, damit sich beide nicht in die Quere kommen.
	 */
	private boolean onBodyBar(double mouseX, double mouseY) {
		return panel.bodyScrolls()
				&& mouseX >= panel.x + panel.width - 6 && mouseX < panel.x + panel.width
				&& mouseY >= panel.bodyTop() && mouseY < panel.bodyTop() + panel.bodyBarHeight();
	}

	private boolean onTitle(double mouseX, double mouseY) {
		return mouseX >= panel.x && mouseX < panel.x + panel.width
				&& mouseY >= panel.y && mouseY < panel.y + RecyclerPanel.titleHeight();
	}

	private boolean onGrip(double mouseX, double mouseY) {
		int size = RecyclerPanel.gripSize();
		return mouseX >= panel.x + panel.width - size && mouseX < panel.x + panel.width
				&& mouseY >= panel.y + panel.height - size && mouseY < panel.y + panel.height;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubled) {
		// Der Anfasser hat Vorrang: Er liegt in der Ecke ueber dem unteren Ende der Leiste.
		resizing = onGrip(event.x(), event.y());
		scrollingBody = !resizing && onBodyBar(event.x(), event.y());

		if (resizing) {
			panel.beginResize(event.x(), event.y());
		} else if (scrollingBody) {
			panel.grabBodyBar(event.y());
		} else {
			panel.beginDrag(event.x(), event.y());
		}
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (resizing) {
			panel.resizeTo(event.x(), event.y());
		} else if (scrollingBody) {
			panel.dragBodyBar(event.y());
		} else {
			panel.dragTo(event.x(), event.y());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		if (resizing) {
			panel.endResize();
			resizing = false;
		} else if (scrollingBody) {
			panel.releaseBodyBar();
			scrollingBody = false;
		} else {
			panel.endDrag();
		}
	}

	@Override
	public void playDownSound(SoundManager soundManager) {
		// Das Anfassen der Titelzeile ist kein Knopfdruck.
	}

	//? if >=26.4 {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		renderChrome(graphics, graphics.mouseX(), graphics.mouseY());
	}
	*///?} else {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		renderChrome(graphics, mouseX, mouseY);
	}
	//?}

	private void renderChrome(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Font font = panel.minecraft().font;
		RecyclerConfig config = panel.config();
		TradeCycler cycler = TradeCycler.INSTANCE;
		int content = panel.contentWidth();
		int left = panel.x + RecyclerPanel.padding();

		graphics.fill(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, PanelTheme.BACKGROUND);
		PanelTheme.frame(graphics, panel.x, panel.y, panel.width, panel.height, PanelTheme.BORDER);

		// Titelzeile: Greifflaeche zum Verschieben
		boolean overTitle = onTitle(mouseX, mouseY);
		graphics.fill(panel.x + 1, panel.y + 1, panel.x + panel.width - 1, panel.y + RecyclerPanel.titleHeight(),
				overTitle ? PanelTheme.TITLE_HOVERED : PanelTheme.TITLE);
		text(graphics, font, Component.translatable("traderecycler.panel.title"),
				left, panel.y + 3, content - 12, PanelTheme.TEXT_ACCENT);
		graphics.text(font, ":::", panel.x + panel.width - 14, panel.y + 3,
				overTitle ? PanelTheme.TEXT : PanelTheme.TEXT_MUTED);

		// Ab hier scrollt der Inhalt mit und wird auf das Fenster beschnitten.
		graphics.enableScissor(panel.x + 1, panel.bodyTop(), panel.x + panel.width - 1, panel.bodyBottom());

		// Gewaehlte Verzauberung
		Component selected = EnchantmentCatalog.byId(config.enchantmentId)
				.map(EnchantmentCatalog.Entry::name)
				.orElse(Component.translatable("traderecycler.panel.no_target"));
		Component selectionLine = panel.multiMode()
				? Component.translatable("traderecycler.panel.candidate", selected, config.level)
				: Component.translatable("traderecycler.panel.target", selected);
		text(graphics, font, selectionLine, left, panel.viewY(panel.selectionY), content, PanelTheme.TEXT);

		// Stufenzeile: Beschriftung links, Wert zwischen den Knoepfen
		Component levelLabel = Component.translatable("traderecycler.panel.level");
		int maxLevel = EnchantmentCatalog.maxLevel(config.enchantmentId);
		Component levelText = maxLevel < 255
				? Component.translatable("traderecycler.panel.level_with_max", levelLabel, maxLevel)
				: levelLabel;
		text(graphics, font, levelText, left, panel.viewY(panel.levelRowY) + 2, content - 44, PanelTheme.TEXT_MUTED);

		int valueX = left + content - 30;
		PanelTheme.panel(graphics, valueX, panel.viewY(panel.levelRowY), 18, 12);
		graphics.centeredText(font, String.valueOf(config.level), valueX + 9, panel.viewY(panel.levelRowY) + 2, PanelTheme.TEXT);

		// Preiszeile
		text(graphics, font, Component.translatable("traderecycler.panel.price"),
				left, panel.viewY(panel.priceLabelY), content, PanelTheme.TEXT_MUTED);

		// Status
		text(graphics, font, statusLine(cycler), left, panel.viewY(panel.statusY), content, statusColor(cycler));
		text(graphics, font, Component.translatable("traderecycler.panel.stats",
						cycler.cycles(), String.format(Locale.ROOT, "%.1f", cycler.cyclesPerSecond())),
				left, panel.viewY(panel.statsY), content, PanelTheme.TEXT_MUTED);

		TradeMatch match = cycler.match();

		if (match != null) {
			graphics.item(match.result(), left, panel.viewY(panel.matchY));
			Component price = match.price() < 0
					? Component.translatable("traderecycler.price.none")
					: Component.literal(String.valueOf(match.price()));
			Component found = EnchantmentCatalog.byId(match.enchantment().toString())
					.map(entry -> (Component) Component.translatable("traderecycler.panel.match_name",
							entry.name(), match.level()))
					.orElseGet(match.result()::getHoverName);
			text(graphics, font, found, left + 20, panel.viewY(panel.matchY), content - 20, PanelTheme.TEXT_ACCENT);
			text(graphics, font, Component.translatable("traderecycler.panel.match_price", price),
					left + 20, panel.viewY(panel.matchY) + 9, content - 20, PanelTheme.TEXT_MUTED);
		} else if (cycler.timeouts() > 0) {
			text(graphics, font, Component.translatable("traderecycler.panel.timeouts", cycler.timeouts()),
					left, panel.viewY(panel.matchY), content, PanelTheme.TEXT_WARN);
		}

		graphics.disableScissor();
		extractGrip(graphics, mouseX, mouseY);
	}

	/** Anfasser unten rechts: Punktdreieck, das zur Ecke hin breiter wird. */
	private void extractGrip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int right = panel.x + panel.width - 3;
		int bottom = panel.y + panel.height - 3;
		int color = onGrip(mouseX, mouseY) ? PanelTheme.TEXT : PanelTheme.TEXT_MUTED;

		for (int row = 0; row < 3; row++) {
			for (int column = 0; column <= row; column++) {
				int dotX = right - column * 3;
				int dotY = bottom - (2 - row) * 3;
				graphics.fill(dotX - 2, dotY - 2, dotX, dotY, color);
			}
		}
	}

	/** Zeichnet Text und kuerzt ihn, wenn er breiter als {@code maxWidth} waere. */
	private static void text(GuiGraphicsExtractor graphics, Font font, Component component,
			int x, int y, int maxWidth, int color) {
		if (font.width(component) <= maxWidth) {
			graphics.text(font, component, x, y, color);
			return;
		}

		graphics.text(font, font.plainSubstrByWidth(component.getString(), maxWidth), x, y, color);
	}

	private static Component statusLine(TradeCycler cycler) {
		return switch (cycler.status()) {
			case RUNNING -> Component.translatable("traderecycler.status.running");
			case FOUND -> Component.translatable("traderecycler.status.found");
			case FAILED -> {
				Component error = cycler.error();
				yield error != null ? error : Component.translatable("traderecycler.status.failed");
			}
			default -> Component.translatable("traderecycler.status.idle");
		};
	}

	private static int statusColor(TradeCycler cycler) {
		return switch (cycler.status()) {
			case RUNNING -> PanelTheme.TEXT_ACTIVE;
			case FOUND -> PanelTheme.TEXT_ACCENT;
			case FAILED -> PanelTheme.TEXT_WARN;
			default -> PanelTheme.TEXT_MUTED;
		};
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
