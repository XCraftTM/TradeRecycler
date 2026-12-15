package dev.traderecycler.cycle;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Ein Angebot, das dem eingestellten Filter entspricht.
 *
 * @param slot        Index des Angebots in der Angebotsliste
 * @param level       gefundene Verzauberungsstufe
 * @param price       Smaragdpreis des Angebots ({@code -1}, wenn nicht in Smaragden bezahlt wird)
 * @param result      Kopie des Ergebnis-Items
 * @param enchantment die Verzauberung, die den Treffer ausgeloest hat
 */
public record TradeMatch(int slot, int level, int price, ItemStack result, Identifier enchantment) {
}
