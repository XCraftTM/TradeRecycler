package dev.traderecycler.cycle;

import dev.traderecycler.config.RecyclerConfig;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prueft die Trefferregeln des Scanners gegen echte Minecraft-Datenstrukturen.
 * Genau hier entscheidet sich, ob beim schnellen Cyclen ein Angebot falsch bewertet wird.
 */
class OfferScannerTest {
	private static HolderLookup.RegistryLookup<Enchantment> enchantments;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();

		// Item-Standardkomponenten sind seit 26.x datengetrieben und muessen gebunden werden,
		// bevor ein ItemStack erzeugt werden kann.
		// Seit 26.3 ist der Lookup in Welt- und Reload-Register aufgeteilt; Verzauberungen
		// liegen im Welt-Teil.
		//? if >=26.3 {
		/*HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
		*///?} else {
		HolderLookup.Provider registries = VanillaRegistries.createLookup();
		//?}
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries)
				.forEach(DataComponentInitializers.PendingComponents::apply);

		enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
	}

	// ------------------------------------------------------------------ Hilfsmittel

	private static RecyclerConfig config(String id, int level, boolean exact, int min, int max) {
		RecyclerConfig config = new RecyclerConfig();
		config.enchantmentId = id;
		config.level = level;
		config.exactLevel = exact;
		config.minPrice = min;
		config.maxPrice = max;
		return config;
	}

	private static ItemStack book(ResourceKey<Enchantment> key, int level) {
		Holder<Enchantment> holder = enchantments.getOrThrow(key);
		ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		stored.set(holder, level);

		ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
		stack.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
		return stack;
	}

	private static ItemStack enchantedTool(ResourceKey<Enchantment> key, int level) {
		Holder<Enchantment> holder = enchantments.getOrThrow(key);
		ItemEnchantments.Mutable applied = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		applied.set(holder, level);

		ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
		stack.set(DataComponents.ENCHANTMENTS, applied.toImmutable());
		return stack;
	}

	private static MerchantOffer emeraldOffer(ItemStack result, int emeralds) {
		return new MerchantOffer(new ItemCost(Items.EMERALD, emeralds),
				Optional.of(new ItemCost(Items.BOOK)), result, 16, 2, 0.05F);
	}

	private static MerchantOffers offers(MerchantOffer... entries) {
		MerchantOffers list = new MerchantOffers();
		list.addAll(java.util.List.of(entries));
		return list;
	}

	// ------------------------------------------------------------------ Tests

	@Test
	void findsBookWithWantedEnchantmentLevelAndPrice() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 19));

		Optional<TradeMatch> match = OfferScanner.scan(list, config("minecraft:mending", 1, false, 1, 64));

		assertTrue(match.isPresent());
		assertEquals(0, match.get().slot());
		assertEquals(1, match.get().level());
		assertEquals(19, match.get().price());
	}

	@Test
	void reportsTheSlotOfTheMatchingOffer() {
		MerchantOffers list = offers(
				emeraldOffer(book(Enchantments.EFFICIENCY, 3), 20),
				emeraldOffer(book(Enchantments.UNBREAKING, 2), 12),
				emeraldOffer(book(Enchantments.MENDING, 1), 30));

		Optional<TradeMatch> match = OfferScanner.scan(list, config("minecraft:mending", 1, false, 1, 64));

		assertTrue(match.isPresent());
		assertEquals(2, match.get().slot());
		assertEquals(30, match.get().price());
	}

	@Test
	void rejectsLevelBelowMinimum() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.EFFICIENCY, 3), 20));

		assertFalse(OfferScanner.scan(list, config("minecraft:efficiency", 5, false, 1, 64)).isPresent());
	}

	@Test
	void acceptsHigherLevelOnlyInMinimumMode() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.EFFICIENCY, 5), 40));

		assertTrue(OfferScanner.scan(list, config("minecraft:efficiency", 3, false, 1, 64)).isPresent());
		assertFalse(OfferScanner.scan(list, config("minecraft:efficiency", 3, true, 1, 64)).isPresent());
		assertTrue(OfferScanner.scan(list, config("minecraft:efficiency", 5, true, 1, 64)).isPresent());
	}

	@Test
	void rejectsPriceOutsideTheRange() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 40));

		assertFalse(OfferScanner.scan(list, config("minecraft:mending", 1, false, 1, 20)).isPresent());
		assertTrue(OfferScanner.scan(list, config("minecraft:mending", 1, false, 40, 40)).isPresent());
	}

	@Test
	void handlesSwappedPriceBounds() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 25));

		assertTrue(OfferScanner.scan(list, config("minecraft:mending", 1, false, 30, 20)).isPresent());
	}

	@Test
	void ignoresTradesWithoutEmeraldCostWhenRequired() {
		MerchantOffer barter = new MerchantOffer(new ItemCost(Items.BOOK, 3), Optional.empty(),
				book(Enchantments.MENDING, 1), 16, 2, 0.05F);
		MerchantOffers list = offers(barter);

		RecyclerConfig strict = config("minecraft:mending", 1, false, 1, 64);
		assertFalse(OfferScanner.scan(list, strict).isPresent());

		RecyclerConfig lenient = config("minecraft:mending", 1, false, 1, 64);
		lenient.requireEmeraldPrice = false;
		Optional<TradeMatch> match = OfferScanner.scan(list, lenient);
		assertTrue(match.isPresent());
		assertEquals(-1, match.get().price());
	}

	@Test
	void readsEnchantmentsOnNormalItemsToo() {
		MerchantOffers list = offers(emeraldOffer(enchantedTool(Enchantments.UNBREAKING, 2), 15));

		assertTrue(OfferScanner.scan(list, config("minecraft:unbreaking", 2, true, 1, 64)).isPresent());
	}

	@Test
	void returnsNothingWithoutATarget() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 19));

		assertFalse(OfferScanner.scan(list, config("", 1, false, 1, 64)).isPresent());
		assertFalse(OfferScanner.scan(list, config("not a valid id", 1, false, 1, 64)).isPresent());
		assertFalse(OfferScanner.scan(new MerchantOffers(), config("minecraft:mending", 1, false, 1, 64)).isPresent());
	}

	@Test
	void detectsEnchantedBookTradesForThePanelVisibility() {
		assertTrue(OfferScanner.hasEnchantedBookTrade(offers(emeraldOffer(book(Enchantments.MENDING, 1), 19))));
		assertFalse(OfferScanner.hasEnchantedBookTrade(
				offers(emeraldOffer(new ItemStack(Items.DIAMOND_PICKAXE), 19))));
		assertFalse(OfferScanner.hasEnchantedBookTrade(new MerchantOffers()));
	}

	@Test
	void readsTheDiscountedPriceOfAnOffer() {
		MerchantOffer offer = emeraldOffer(book(Enchantments.MENDING, 1), 30);
		offer.setSpecialPriceDiff(-10);

		MerchantOffers list = offers(offer);
		Optional<TradeMatch> match = OfferScanner.scan(list, config("minecraft:mending", 1, false, 1, 25));

		assertTrue(match.isPresent(), "Rabattierter Preis muss die Preisspanne treffen");
		assertEquals(20, match.get().price());
	}

	// ------------------------------------------------------------------ Mehrfachmodus

	private static RecyclerConfig multiConfig(RecyclerConfig.Target... targets) {
		RecyclerConfig config = config("minecraft:mending", 1, false, 1, 64);
		config.multiEnchantmentMode = true;
		config.targets = new java.util.ArrayList<>(java.util.List.of(targets));
		return config;
	}

	@Test
	void multiModeMatchesAnyTargetOfTheList() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.UNBREAKING, 3), 22));

		RecyclerConfig config = multiConfig(
				new RecyclerConfig.Target("minecraft:efficiency", 5),
				new RecyclerConfig.Target("minecraft:unbreaking", 3));

		Optional<TradeMatch> match = OfferScanner.scan(list, config);

		assertTrue(match.isPresent());
		assertEquals("minecraft:unbreaking", match.get().enchantment().toString());
		assertEquals(3, match.get().level());
	}

	@Test
	void multiModeRespectsThePerTargetLevel() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.UNBREAKING, 2), 22));

		assertFalse(OfferScanner.scan(list,
				multiConfig(new RecyclerConfig.Target("minecraft:unbreaking", 3))).isPresent());
		assertTrue(OfferScanner.scan(list,
				multiConfig(new RecyclerConfig.Target("minecraft:unbreaking", 2))).isPresent());
	}

	@Test
	void multiModeIgnoresTheSingleSelectionAndAnEmptyList() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 19));

		// Einzelauswahl steht auf mending, die Liste enthaelt etwas anderes.
		assertFalse(OfferScanner.scan(list,
				multiConfig(new RecyclerConfig.Target("minecraft:efficiency", 1))).isPresent());
		assertFalse(OfferScanner.scan(list, multiConfig()).isPresent());
	}

	@Test
	void multiModeKeepsTheFirstOfferWhenSeveralMatch() {
		MerchantOffers list = offers(
				emeraldOffer(book(Enchantments.EFFICIENCY, 4), 18),
				emeraldOffer(book(Enchantments.MENDING, 1), 20));

		RecyclerConfig config = multiConfig(
				new RecyclerConfig.Target("minecraft:mending", 1),
				new RecyclerConfig.Target("minecraft:efficiency", 4));

		Optional<TradeMatch> match = OfferScanner.scan(list, config);

		assertTrue(match.isPresent());
		assertEquals(0, match.get().slot());
		assertEquals("minecraft:efficiency", match.get().enchantment().toString());
	}

	@Test
	void multiModeStillHonoursThePriceRange() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 40));

		RecyclerConfig config = multiConfig(new RecyclerConfig.Target("minecraft:mending", 1));
		config.maxPrice = 20;

		assertFalse(OfferScanner.scan(list, config).isPresent());
	}

	@Test
	void reportsTheMatchedEnchantment() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 19));

		Optional<TradeMatch> match = OfferScanner.scan(list, config("minecraft:mending", 1, false, 1, 64));

		assertTrue(match.isPresent());
		assertEquals("minecraft:mending", match.get().enchantment().toString());
	}

	// ------------------------------------------------------------------ Preisspanne je Ziel

	@Test
	void perTargetPriceRangeOverridesTheGeneralOne() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 40));

		RecyclerConfig config = multiConfig(
				new RecyclerConfig.Target("minecraft:mending", 1, 35, 45));
		// Die allgemeine Spanne wuerde den Preis ausschliessen.
		config.minPrice = 1;
		config.maxPrice = 20;

		Optional<TradeMatch> match = OfferScanner.scan(list, config);

		assertTrue(match.isPresent());
		assertEquals(40, match.get().price());
	}

	@Test
	void targetWithoutOwnRangeUsesTheGeneralOne() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 40));

		RecyclerConfig config = multiConfig(new RecyclerConfig.Target("minecraft:mending", 1));
		config.minPrice = 1;
		config.maxPrice = 20;
		assertFalse(OfferScanner.scan(list, config).isPresent());

		config.maxPrice = 64;
		assertTrue(OfferScanner.scan(list, config).isPresent());
	}

	@Test
	void eachTargetIsJudgedByItsOwnRange() {
		MerchantOffers list = offers(
				emeraldOffer(book(Enchantments.EFFICIENCY, 5), 60),
				emeraldOffer(book(Enchantments.MENDING, 1), 12));

		RecyclerConfig config = multiConfig(
				// Efficiency nur billig, Mending auch teuer - nur das zweite Angebot passt.
				new RecyclerConfig.Target("minecraft:efficiency", 5, 1, 20),
				new RecyclerConfig.Target("minecraft:mending", 1, 1, 30));

		Optional<TradeMatch> match = OfferScanner.scan(list, config);

		assertTrue(match.isPresent());
		assertEquals(1, match.get().slot());
		assertEquals("minecraft:mending", match.get().enchantment().toString());
	}

	@Test
	void perTargetRangeAlsoWorksWithSwappedBounds() {
		MerchantOffers list = offers(emeraldOffer(book(Enchantments.MENDING, 1), 25));

		RecyclerConfig config = multiConfig(
				new RecyclerConfig.Target("minecraft:mending", 1, 30, 20));

		assertTrue(OfferScanner.scan(list, config).isPresent());
	}
}
