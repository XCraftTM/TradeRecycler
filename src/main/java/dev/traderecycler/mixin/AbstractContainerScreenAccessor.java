package dev.traderecycler.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Zugriff auf die Position des Vanilla-Fensters, um das Panel links davon zu platzieren. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int traderecycler$leftPos();

	@Accessor("topPos")
	int traderecycler$topPos();

	@Accessor("imageWidth")
	int traderecycler$imageWidth();

	@Accessor("imageHeight")
	int traderecycler$imageHeight();
}
