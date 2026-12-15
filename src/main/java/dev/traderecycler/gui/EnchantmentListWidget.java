package dev.traderecycler.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Scrollbare Auswahlliste der Verzauberungen. */
public final class EnchantmentListWidget extends AbstractWidget {
	private static final int ROW_HEIGHT = RecyclerPanel.LIST_ROW_HEIGHT;

	private final Consumer<EnchantmentCatalog.Entry> onSelect;
	private final List<EnchantmentCatalog.Entry> entries = new ArrayList<>();
	private final ScrollBar scrollBar = new ScrollBar();

	private String filter = "";
	private String selectedId = "";
	private int scroll;

	public EnchantmentListWidget(int x, int y, int width, int height, Consumer<EnchantmentCatalog.Entry> onSelect) {
		super(x, y, width, height, Component.translatable("traderecycler.panel.enchantment"));
		this.onSelect = onSelect;
		rebuild();
	}

	public void setFilter(String value) {
		String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);

		if (!normalized.equals(filter)) {
			filter = normalized;
			scroll = 0;
			rebuild();
		}
	}

	public void setSelectedId(String id) {
		selectedId = id == null ? "" : id;
	}

	/** Scrollt die aktuelle Auswahl in den sichtbaren Bereich. */
	public void scrollToSelection() {
		for (int i = 0; i < entries.size(); i++) {
			if (entries.get(i).id().toString().equals(selectedId)) {
				int rows = rows();

				if (i < scroll || i >= scroll + rows) {
					scroll = Math.clamp(i - rows / 2, 0, maxScroll());
				}

				return;
			}
		}
	}

	public void rebuild() {
		entries.clear();

		for (EnchantmentCatalog.Entry entry : EnchantmentCatalog.all()) {
			if (filter.isEmpty() || entry.searchKey().contains(filter)) {
				entries.add(entry);
			}
		}

		scroll = Math.clamp(scroll, 0, maxScroll());
	}

	private int rows() {
		return Math.max(1, height / ROW_HEIGHT);
	}

	private int maxScroll() {
		return Math.max(0, entries.size() - rows());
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
		if (!this.visible) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		PanelTheme.panel(graphics, getX(), getY(), width, height);

		if (entries.isEmpty()) {
			graphics.text(font, Component.translatable("traderecycler.panel.no_results"),
					getX() + 4, getY() + 4, PanelTheme.TEXT_MUTED);
			return;
		}

		int rows = rows();
		int textWidth = width - 8 - (maxScroll() > 0 ? ScrollBar.WIDTH + 2 : 0);

		for (int row = 0; row < rows && row + scroll < entries.size(); row++) {
			EnchantmentCatalog.Entry entry = entries.get(row + scroll);
			int rowY = getY() + row * ROW_HEIGHT;
			boolean selected = entry.id().toString().equals(selectedId);
			boolean hovered = mouseX >= getX() && mouseX < getRight()
					&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;

			if (selected) {
				graphics.fill(getX() + 1, rowY, getRight() - 1, rowY + ROW_HEIGHT, PanelTheme.ROW_SELECTED);
			} else if (hovered) {
				graphics.fill(getX() + 1, rowY, getRight() - 1, rowY + ROW_HEIGHT, PanelTheme.ROW_HOVERED);
			}

			String label = font.plainSubstrByWidth(entry.name().getString(), textWidth);
			graphics.text(font, label, getX() + 4, rowY + 2, selected ? PanelTheme.TEXT_ACCENT : PanelTheme.TEXT);
		}

		scrollBar.render(graphics, getRight(), getY(), height, rows, entries.size(), scroll);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubled) {
		// Klick auf die Bildlaufleiste greift sie, statt eine Zeile auszuwaehlen.
		if (maxScroll() > 0 && scrollBar.isOnBar(event.x(), getRight())) {
			scroll = scrollBar.grab(event.y(), getY(), height, rows(), entries.size(), scroll);
			return;
		}

		int row = ((int) event.y() - getY()) / ROW_HEIGHT;
		int index = row + scroll;

		if (row < 0 || row >= rows() || index < 0 || index >= entries.size()) {
			return;
		}

		EnchantmentCatalog.Entry entry = entries.get(index);
		selectedId = entry.id().toString();
		onSelect.accept(entry);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (scrollBar.dragging()) {
			scroll = scrollBar.drag(event.y(), getY(), height, rows(), entries.size(), scroll);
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
