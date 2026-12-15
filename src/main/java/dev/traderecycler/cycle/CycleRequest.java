package dev.traderecycler.cycle;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Loest einen Cycle beim Server aus.
 *
 * <p>Das Server-Plugin (TradeCycle) horcht auf {@code InventoryClickEvent} mit
 * {@code ClickType.SWAP_OFFHAND} — also auf genau den Container-Klick, den der Vanilla-Client
 * schickt, wenn im geoeffneten Handelsfenster die Offhand-Taste gedrueckt wird, waehrend der
 * Mauszeiger ueber einem Slot steht. Das ist etwas anderes als das Offhand-Tausch-Paket
 * ausserhalb von GUIs. Hier wird deshalb exakt dieser Klick nachgebildet:
 * {@link ContainerInput#SWAP} mit der Offhand als Zielknopf auf einem Inventarslot.
 *
 * <p>Gesendet wird das Paket direkt, statt ueber
 * {@code MultiPlayerGameMode#handleContainerInput}: Dieser Weg wuerde den Tausch lokal vorhersagen
 * und das Offhand-Item bei jedem Cycle sichtbar hin- und herspringen lassen. Das Plugin bricht das
 * Event ohnehin ab, es aendert sich serverseitig also nichts — entsprechend wird eine leere
 * Aenderungsliste mitgeschickt.
 */
public final class CycleRequest {
	/** Knopfnummer der Offhand bei einem SWAP-Klick (Vanilla: 40). */
	private static final byte OFFHAND_BUTTON = (byte) Inventory.SLOT_OFFHAND;

	private CycleRequest() {
	}

	/**
	 * Sendet eine Cycle-Anfrage.
	 *
	 * @param slotOverride fester Inventarslot (0-35) oder {@code -1} fuer automatische Wahl
	 * @return true, wenn die Anfrage rausgegangen ist
	 */
	public static boolean send(Minecraft minecraft, MerchantMenu menu, int slotOverride) {
		LocalPlayer player = minecraft.player;
		ClientPacketListener connection = minecraft.getConnection();

		if (player == null || connection == null) {
			return false;
		}

		Slot slot = pickSlot(menu, player, slotOverride);

		if (slot == null) {
			return false;
		}

		HashedStack carried = HashedStack.create(menu.getCarried(), connection.decoratedHashOpsGenenerator());
		connection.send(new ServerboundContainerClickPacket(
				menu.containerId,
				menu.getStateId(),
				(short) slot.index,
				OFFHAND_BUTTON,
				ContainerInput.SWAP,
				new Int2ObjectOpenHashMap<>(),
				carried));
		return true;
	}

	/**
	 * Waehlt den Inventarslot, auf dem der Offhand-Tausch ausgefuehrt wird.
	 *
	 * <p>Bevorzugt wird ein leerer Slot: Falls doch einmal ohne Plugin gespielt wird, bleibt der
	 * Tausch dann folgenlos, solange auch die Offhand leer ist.
	 */
	private static Slot pickSlot(MerchantMenu menu, LocalPlayer player, int slotOverride) {
		Inventory inventory = player.getInventory();
		Slot firstPlayerSlot = null;
		Slot emptySlot = null;
		Slot selectedSlot = null;

		for (Slot slot : menu.slots) {
			if (slot.container != inventory) {
				continue;
			}

			int containerSlot = slot.getContainerSlot();

			if (slotOverride >= 0) {
				if (containerSlot == slotOverride) {
					return slot;
				}

				continue;
			}

			if (firstPlayerSlot == null) {
				firstPlayerSlot = slot;
			}

			if (emptySlot == null && !slot.hasItem()) {
				emptySlot = slot;
			}

			if (selectedSlot == null && containerSlot == inventory.getSelectedSlot()) {
				selectedSlot = slot;
			}
		}

		if (emptySlot != null) {
			return emptySlot;
		}

		return selectedSlot != null ? selectedSlot : firstPlayerSlot;
	}
}
