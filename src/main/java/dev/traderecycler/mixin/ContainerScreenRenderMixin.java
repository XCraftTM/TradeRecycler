package dev.traderecycler.mixin;

import dev.traderecycler.gui.RecyclerPanel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeichnet das Panel direkt nach dem Inhalt des Handelsfensters.
 *
 * <p>Im normalen Widget-Durchlauf waere das Panel vor {@code extractContents} an der Reihe -
 * die Items der Handelsslots wuerden dann darueber liegen, weil sie in derselben Renderschicht
 * spaeter gezeichnet werden. Hier wird bewusst nicht das Fabric-Event {@code afterForeground}
 * benutzt: Das feuert bei Behaelter-Bildschirmen zweimal pro Bild (einmal hier und einmal nach
 * dem gesamten Bildschirm), das Panel wuerde also doppelt gezeichnet.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenRenderMixin {
	//? if >=26.4 {
	/*@Inject(
			method = "extractRenderState",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;"
							+ "extractContents(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
					shift = At.Shift.AFTER))
	private void traderecycler$renderPanel(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		RecyclerPanel.renderAttached((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY(), 0.0F);
	}
	*///?} else {
	@Inject(
			method = "extractRenderState",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;"
							+ "extractContents(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
					shift = At.Shift.AFTER))
	private void traderecycler$renderPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta,
			CallbackInfo ci) {
		RecyclerPanel.renderAttached((Screen) (Object) this, graphics, mouseX, mouseY, delta);
	}
	//?}
}
