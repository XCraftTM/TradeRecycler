package dev.traderecycler.gui;

import dev.traderecycler.config.RecyclerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Zielliste des Mehrfachmodus.
 *
 * <p>Jede Zeile zeigt Verzauberung, Stufe und die eigene Preisspanne. Ein Klick auf das Kreuz am
 * rechten Rand entfernt den Eintrag, ein Klick auf den Rest der Zeile laedt ihn zum Bearbeiten
 * zurueck in die Felder darueber.
 */
final class TargetListWidget extends AbstractWidget {
	private static final int ROW_HEIGHT = RecyclerPanel.LIST_ROW_HEIGHT;
	private static final int REMOVE_WIDTH = 10;

	private final RecyclerConfig config;
	private final Consumer<RecyclerConfig.Target> onEdit;
	private final ScrollBar scrollBar = new ScrollBar();
	private int scroll;

	TargetListWidget(int x, int y, int width, int height, RecyclerConfig config,
			Consumer<RecyclerConfig.Target> onEdit) {
		super(x, y, width, height, Component.translatable("traderecycler.panel.targets"));
		this.config = config;
		this.onEdit = onEdit;
	}

	private int rows() {
		return Math.max(1, height / ROW_HEIGHT);
	}

	private int maxScroll() {
		return Math.max(0, config.targets.size() - rows());
	}

	//? if >=26.4 {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		renderList(graphics, graphics.mouseX(), graphics.mouseY());
	}
	*///?} else {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		renderList(graphics, mouseX, mouseY);
	}
	//?}

	private void renderList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Font font = Minecraft.getInstance().font;
		PanelTheme.panel(graphics, getX(), getY(), width, height);

		List<RecyclerConfig.Target> targets = config.targets;

		if (targets.isEmpty()) {
			graphics.text(font, Component.translatable("traderecycler.panel.no_targets"),
					getX() + 4, getY() + 2, PanelTheme.TEXT_MUTED);
			return;
		}

		scroll = Math.clamp(scroll, 0, maxScroll());
		int rows = rows();

		for (int row = 0; row < rows && row + scroll < targets.size(); row++) {
			RecyclerConfig.Target target = targets.get(row + scroll);
			int rowY = getY() + row * ROW_HEIGHT;
			boolean hovered = mouseX >= getX() && mouseX < getRight()
					&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
			boolean overRemove = hovered && isOnRemove(mouseX);

			if (hovered) {
				graphics.fill(getX() + 1, rowY, getRight() - 1, rowY + ROW_HEIGHT,
						overRemove ? PanelTheme.ROW_REMOVE : PanelTheme.ROW_HOVERED);
			}

			String price = target.minPrice(config) + "-" + target.maxPrice(config);
			int priceWidth = font.width(price);
			int barSpace = maxScroll() > 0 ? ScrollBar.WIDTH + 2 : 0;
			graphics.text(font, price, getRight() - REMOVE_WIDTH - priceWidth - 2 - barSpace, rowY + 2,
					PanelTheme.TEXT_MUTED);

			String name = EnchantmentCatalog.byId(target.id)
					.map(entry -> entry.name().getString())
					.orElse(target.id);
			String label = font.plainSubstrByWidth(name + " " + target.level,
					width - REMOVE_WIDTH - priceWidth - 10 - barSpace);
			graphics.text(font, label, getX() + 4, rowY + 2, PanelTheme.TEXT);

			graphics.text(font, "x", getRight() - 8 - (maxScroll() > 0 ? ScrollBar.WIDTH + 2 : 0), rowY + 2,
					overRemove ? PanelTheme.TEXT_WARN : PanelTheme.TEXT_MUTED);
		}

		scrollBar.render(graphics, getRight(), getY(), height, rows, config.targets.size(), scroll);
	}

	/** Rechter Bereich einer Zeile: das Kreuz zum Entfernen (ohne die Bildlaufleiste). */
	private boolean isOnRemove(double mouseX) {
		int barSpace = maxScroll() > 0 ? ScrollBar.WIDTH + 2 : 0;
		return mouseX >= getRight() - REMOVE_WIDTH - barSpace && mouseX < getRight() - barSpace;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubled) {
		// Klick auf die Bildlaufleiste greift sie, statt einen Eintrag zu treffen.
		if (maxScroll() > 0 && scrollBar.isOnBar(event.x(), getRight())) {
			scroll = scrollBar.grab(event.y(), getY(), height, rows(), config.targets.size(), scroll);
			return;
		}

		int row = ((int) event.y() - getY()) / ROW_HEIGHT;
		int index = row + scroll;

		if (row < 0 || row >= rows() || index < 0 || index >= config.targets.size()) {
			return;
		}

		if (isOnRemove(event.x())) {
			config.removeTarget(index);
			scroll = Math.clamp(scroll, 0, maxScroll());
			return;
		}

		onEdit.accept(config.targets.get(index));
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (scrollBar.dragging()) {
			scroll = scrollBar.drag(event.y(), getY(), height, rows(), config.targets.size(), scroll);
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		scrollBar.stop();
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!this.visible || !isMouseOver(mouseX, mouseY) || maxScroll() <= 0) {
			return false;
		}

		scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
		return true;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
