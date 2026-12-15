package dev.traderecycler.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Zugriff auf die Widget-Listen eines Screens.
 *
 * <p>Das Panel traegt seine Bedienelemente bewusst nur in {@code children} und {@code narratables}
 * ein, nicht in {@code renderables}: Gezeichnet wird es selbst und erst nach dem Inhalt des
 * Handelsfensters, damit die Items der Handelsslots nicht darueber liegen.
 */
@Mixin(Screen.class)
public interface ScreenWidgetsAccessor {
	@Accessor("children")
	List<GuiEventListener> traderecycler$children();

	@Accessor("narratables")
	List<NarratableEntry> traderecycler$narratables();
}
