package dev.traderecycler.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Liste aller Verzauberungen der aktuellen Welt.
 *
 * <p>Die Verzauberungs-Registry ist datengetrieben und kommt vom Server, deshalb wird der
 * Katalog beim Oeffnen des Handels-GUIs neu aufgebaut. So tauchen auch Verzauberungen aus
 * Datapacks oder Server-Mods in der Liste auf.
 */
public final class EnchantmentCatalog {
	/**
	 * Ein Eintrag der Auswahlliste.
	 *
	 * @param id        Registry-ID, z.B. {@code minecraft:mending}
	 * @param name      uebersetzter Anzeigename
	 * @param maxLevel  hoechste Stufe laut Definition
	 * @param searchKey vorberechneter Kleinbuchstaben-Suchtext (Name + ID)
	 */
	public record Entry(Identifier id, Component name, int maxLevel, String searchKey) {
	}

	private static List<Entry> entries = List.of();
	private static Map<String, Entry> entriesById = Map.of();
	private static Registry<Enchantment> source;

	private EnchantmentCatalog() {
	}

	/** Baut den Katalog aus der Registry der geladenen Welt neu auf. */
	public static void refresh() {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.level == null) {
			return;
		}

		Registry<Enchantment> registry = minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

		// Das Plugin oeffnet das Handelsfenster bei jedem Cycle neu - ohne diesen Schnelltest
		// wuerde die Registry dabei jedes Mal komplett neu durchlaufen und sortiert.
		if (registry == source && !entries.isEmpty()) {
			return;
		}

		source = registry;
		List<Entry> list = new ArrayList<>();
		Map<String, Entry> index = new HashMap<>();

		registry.listElements().forEach(holder -> {
			Identifier id = holder.key().identifier();
			Component name = holder.value().description();
			String searchKey = (name.getString() + " " + id).toLowerCase(Locale.ROOT);
			Entry entry = new Entry(id, name, Math.max(1, holder.value().getMaxLevel()), searchKey);
			list.add(entry);
			index.put(id.toString(), entry);
		});

		list.sort(Comparator.comparing(entry -> entry.name().getString().toLowerCase(Locale.ROOT)));
		entries = List.copyOf(list);
		entriesById = Map.copyOf(index);
	}

	public static List<Entry> all() {
		return entries;
	}

	public static Optional<Entry> byId(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}

		return Optional.ofNullable(entriesById.get(id));
	}

	/** Hoechste Stufe der gewaehlten Verzauberung; 255, wenn sie (noch) nicht bekannt ist. */
	public static int maxLevel(String id) {
		return byId(id).map(Entry::maxLevel).orElse(255);
	}
}
