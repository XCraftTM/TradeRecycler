package dev.traderecycler.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Farben und kleine Zeichenhelfer des Panels. */
public final class PanelTheme {
	public static final int BACKGROUND = 0xE81A1A20;
	public static final int BACKGROUND_INNER = 0xFF121216;
	public static final int BORDER = 0xFF4A4A57;
	public static final int SEPARATOR = 0xFF33333D;
	public static final int TITLE = 0xFF23232B;
	public static final int TITLE_HOVERED = 0xFF32323D;

	public static final int TEXT = 0xFFE6E6EA;
	public static final int TEXT_MUTED = 0xFF9A9AA6;
	public static final int TEXT_ACCENT = 0xFF6FE08F;
	public static final int TEXT_WARN = 0xFFFF7A7A;
	public static final int TEXT_ACTIVE = 0xFFFFD166;

	public static final int ROW_SELECTED = 0xFF2D6A4A;
	public static final int ROW_HOVERED = 0x33FFFFFF;
	public static final int ROW_REMOVE = 0x33FF7A7A;
	public static final int SCROLL_TRACK = 0xFF2A2A31;
	public static final int SCROLL_THUMB = 0xFF6A6A78;
	public static final int SCROLL_THUMB_ACTIVE = 0xFF9A9AA6;

	private PanelTheme() {
	}

	/** Gefuellte Flaeche mit Rahmen. */
	public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, BACKGROUND_INNER);
		frame(graphics, x, y, width, height, BORDER);
	}

	/** Nur der Rahmen, 1 Pixel stark. */
	public static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
		graphics.fill(x, y, x + width, y + 1, color);
		graphics.fill(x, y + height - 1, x + width, y + height, color);
		graphics.fill(x, y + 1, x + 1, y + height - 1, color);
		graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
	}

	public static void separator(GuiGraphicsExtractor graphics, int x, int y, int width) {
		graphics.fill(x, y, x + width, y + 1, SEPARATOR);
	}
}
