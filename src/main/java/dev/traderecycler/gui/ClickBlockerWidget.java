package dev.traderecycler.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/**
 * Unsichtbares Widget in Panelgroesse, das uebrig gebliebene Klicks schluckt.
 *
 * <p>Ohne das wuerde ein Klick auf eine freie Stelle des Panels als Klick neben das
 * Handelsfenster gelten und ein gehaltenes Item fallen lassen. Es wird als letztes
 * hinzugefuegt, damit alle echten Bedienelemente vorher an der Reihe sind.
 */
final class ClickBlockerWidget extends AbstractWidget {
	ClickBlockerWidget(RecyclerPanel panel) {
		super(panel.x, panel.y, panel.width, panel.height, Component.empty());
	}

	//? if >=26.4 {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		// zeichnet nichts
	}
	*///?} else {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// zeichnet nichts
	}
	//?}

	@Override
	protected boolean isValidClickButton(MouseButtonInfo buttonInfo) {
		return true;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubled) {
		// verschluckt den Klick
	}

	@Override
	public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager) {
		// kein Klickgeraeusch
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		// nicht vorlesen
	}
}
