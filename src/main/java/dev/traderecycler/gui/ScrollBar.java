package dev.traderecycler.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Bedienbare Bildlaufleiste der Panel-Listen.
 *
 * <p>Haelt nur den Ziehzustand; die Geometrie kommt bei jedem Aufruf vom Widget, damit die Leiste
 * mit dem Panel mitwandert, wenn es verschoben wird.
 */
final class ScrollBar {
	/** Sichtbare Breite der Leiste. */
	static final int WIDTH = 3;
	/** Die Leiste laesst sich etwas neben ihrer sichtbaren Breite greifen. */
	private static final int GRAB_MARGIN = 3;
	private static final int MIN_THUMB = 8;

	private boolean dragging;
	private int grabOffset;

	boolean dragging() {
		return dragging;
	}

	void stop() {
		dragging = false;
	}

	/** true, wenn die Maus waagerecht im Bereich der Leiste liegt. */
	boolean isOnBar(double mouseX, int right) {
		return mouseX >= right - WIDTH - GRAB_MARGIN;
	}

	void render(GuiGraphicsExtractor graphics, int right, int top, int trackHeight,
			int visibleRows, int total, int scroll) {
		int maxScroll = maxScroll(visibleRows, total);

		if (maxScroll <= 0) {
			return;
		}

		int thumb = thumbHeight(trackHeight, visibleRows, total);
		int thumbY = top + (trackHeight - thumb) * Math.clamp(scroll, 0, maxScroll) / maxScroll;
		int x = right - WIDTH - 1;

		graphics.fill(x, top, x + WIDTH, top + trackHeight, PanelTheme.SCROLL_TRACK);
		graphics.fill(x, thumbY, x + WIDTH, thumbY + thumb,
				dragging ? PanelTheme.SCROLL_THUMB_ACTIVE : PanelTheme.SCROLL_THUMB);
	}

	/**
	 * Beginnt das Ziehen.
	 *
	 * <p>Trifft der Klick den Greifer, behaelt er seine Lage darunter; trifft er die Spur darueber
	 * oder darunter, springt der Greifer mittig unter den Zeiger.
	 *
	 * @return die neue Scrollposition
	 */
	int grab(double mouseY, int top, int trackHeight, int visibleRows, int total, int scroll) {
		int maxScroll = maxScroll(visibleRows, total);

		if (maxScroll <= 0) {
			return scroll;
		}

		int thumb = thumbHeight(trackHeight, visibleRows, total);
		int thumbY = top + (trackHeight - thumb) * Math.clamp(scroll, 0, maxScroll) / maxScroll;
		dragging = true;

		if (mouseY >= thumbY && mouseY < thumbY + thumb) {
			grabOffset = (int) Math.round(mouseY) - thumbY;
			return scroll;
		}

		grabOffset = thumb / 2;
		return drag(mouseY, top, trackHeight, visibleRows, total, scroll);
	}

	/** Neue Scrollposition waehrend des Ziehens. */
	int drag(double mouseY, int top, int trackHeight, int visibleRows, int total, int scroll) {
		int maxScroll = maxScroll(visibleRows, total);
		int span = trackHeight - thumbHeight(trackHeight, visibleRows, total);

		if (maxScroll <= 0 || span <= 0) {
			return Math.clamp(scroll, 0, Math.max(0, maxScroll));
		}

		double offset = mouseY - grabOffset - top;
		return Math.clamp((int) Math.round(offset * maxScroll / span), 0, maxScroll);
	}

	static int maxScroll(int visibleRows, int total) {
		return Math.max(0, total - visibleRows);
	}

	private static int thumbHeight(int trackHeight, int visibleRows, int total) {
		int minThumb = Math.min(MIN_THUMB, Math.max(1, trackHeight));
		return Math.clamp(trackHeight * visibleRows / Math.max(1, total), minThumb, Math.max(1, trackHeight));
	}
}
