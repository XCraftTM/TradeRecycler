package dev.traderecycler.cycle;

import dev.traderecycler.config.RecyclerConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Prueft Handelsangebote gegen die eingestellten Ziele.
 *
 * <p>Bewusst ohne jeden Seiteneffekt und ohne Zugriff auf Render- oder Netzwerkzustand:
 * Der Scan laeuft im Paket-Handler auf dem Main-Thread und muss deterministisch sein.
 */
public final class OfferScanner {
	private OfferScanner() {
	}

	/** Ein aufgeloestes Ziel: Verzauberungs-ID, geforderte Stufe und Preisspanne. */
	private record Target(Identifier id, int level, int minPrice, int maxPrice) {
	}

	/**
	 * Liefert das erste Angebot, das eines der Ziele und die Preisspanne erfuellt.
	 *
	 * <p>Im Mehrfachmodus gilt ein Angebot als Treffer, sobald es zu irgendeinem Ziel der Liste
	 * passt. Jedes Ziel bringt seine eigene Preisspanne mit; fehlt sie, gilt die allgemeine aus der
	 * Konfiguration. Die Angebote werden in ihrer Reihenfolge geprueft, damit bei mehreren Treffern
	 * immer dasselbe - das oberste - Angebot gemeldet wird.
	 */
	public static Optional<TradeMatch> scan(MerchantOffers offers, RecyclerConfig config) {
		if (offers == null || offers.isEmpty()) {
			return Optional.empty();
		}

		List<Target> targets = resolveTargets(config);

		if (targets.isEmpty()) {
			return Optional.empty();
		}

		for (int i = 0; i < offers.size(); i++) {
			MerchantOffer offer = offers.get(i);

			if (offer == null) {
				continue;
			}

			int price = emeraldPrice(offer);

			if (price < 0 && config.requireEmeraldPrice) {
				continue;
			}

			ItemStack result = offer.getResult();

			for (Target target : targets) {
				int level = enchantmentLevel(result, target.id());

				if (level <= 0) {
					continue;
				}

				if (config.exactLevel ? level != target.level() : level < target.level()) {
					continue;
				}

				// Preis nur pruefen, wenn das Angebot ueberhaupt in Smaragden bezahlt wird.
				if (price >= 0 && (price < target.minPrice() || price > target.maxPrice())) {
					continue;
				}

				return Optional.of(new TradeMatch(i, level, price, result.copy(), target.id()));
			}
		}

		return Optional.empty();
	}

	/** true, wenn mindestens ein Angebot ein verzaubertes Buch (bzw. gespeicherte Verzauberungen) liefert. */
	public static boolean hasEnchantedBookTrade(MerchantOffers offers) {
		if (offers == null) {
			return false;
		}

		for (MerchantOffer offer : offers) {
			if (offer == null) {
				continue;
			}

			ItemStack result = offer.getResult();

			if (result.is(Items.ENCHANTED_BOOK)) {
				return true;
			}

			ItemEnchantments stored = result.get(DataComponents.STORED_ENCHANTMENTS);

			if (stored != null && !stored.isEmpty()) {
				return true;
			}
		}

		return false;
	}

	/** Stufe der gesuchten Verzauberung auf dem Item, oder 0. */
	public static int enchantmentLevel(ItemStack stack, Identifier target) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}

		int level = levelIn(stack.get(DataComponents.STORED_ENCHANTMENTS), target);

		if (level <= 0) {
			level = levelIn(stack.get(DataComponents.ENCHANTMENTS), target);
		}

		return level;
	}

	/** Smaragdkosten eines Angebots, oder {@code -1}, wenn keine Seite in Smaragden bezahlt wird. */
	public static int emeraldPrice(MerchantOffer offer) {
		ItemStack costA = offer.getCostA();

		if (costA.is(Items.EMERALD)) {
			return costA.getCount();
		}

		ItemStack costB = offer.getCostB();

		if (costB.is(Items.EMERALD)) {
			return costB.getCount();
		}

		return -1;
	}

	/** Loest die konfigurierten Ziele einmal pro Scan auf, statt in der inneren Schleife. */
	private static List<Target> resolveTargets(RecyclerConfig config) {
		List<RecyclerConfig.Target> configured = config.activeTargets();
		List<Target> resolved = new ArrayList<>(configured.size());

		for (RecyclerConfig.Target target : configured) {
			Identifier id = Identifier.tryParse(target.id);

			if (id != null) {
				// Reihenfolge der Preisfelder ist egal.
				int min = target.minPrice(config);
				int max = target.maxPrice(config);
				resolved.add(new Target(id, Math.max(1, target.level),
						Math.min(min, max), Math.max(min, max)));
			}
		}

		return resolved;
	}

	private static int levelIn(ItemEnchantments enchantments, Identifier target) {
		if (enchantments == null || enchantments.isEmpty()) {
			return 0;
		}

		for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
			Optional<ResourceKey<Enchantment>> key = entry.getKey().unwrapKey();

			if (key.isPresent() && key.get().identifier().equals(target)) {
				return entry.getIntValue();
			}
		}

		return 0;
	}
}
