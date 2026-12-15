package dev.traderecycler.cycle;

import dev.traderecycler.TradeRecycler;
import dev.traderecycler.config.RecyclerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.Optional;

/**
 * Zustandsautomat fuer das automatische Cyclen.
 *
 * <p>Der Ablauf ist streng paketgetrieben: Es ist immer hoechstens eine Anfrage unterwegs.
 * Erst wenn der Server mit neuen Angeboten antwortet, wird gescannt und die naechste
 * Anfrage gesendet. Dadurch laeuft der Zyklus so schnell wie die Serverantwort und es kann
 * kein Angebot uebersprungen oder doppelt gewertet werden. Ein Watchdog im Client-Tick
 * sendet nur dann erneut, wenn die Antwort ausbleibt.
 *
 * <p>Das Server-Plugin oeffnet das Handelsfenster nach jedem Cycle neu. Zwischen Schliessen und
 * Oeffnen gibt es kurz gar keinen Screen — deshalb bricht ein fehlender Screen den Lauf nicht
 * sofort ab, sondern erst nach einer kurzen Karenzzeit.
 */
public final class TradeCycler {
	public static final TradeCycler INSTANCE = new TradeCycler();

	/** So viele Ticks darf das Handelsfenster fehlen, bevor der Lauf endet (Plugin oeffnet neu). */
	private static final int SCREEN_GRACE_TICKS = 40;

	public enum Status {
		IDLE,
		RUNNING,
		FOUND,
		FAILED
	}

	private Status status = Status.IDLE;
	private boolean awaitingResponse;
	private long requestedAtNanos;
	private long nextRequestAtNanos;
	private int consecutiveTimeouts;
	private int ticksWithoutScreen;
	private int totalTimeouts;
	private int cycles;
	private long startedAtNanos;
	private long finishedAtNanos;
	private TradeMatch match;
	private Component error;

	private TradeCycler() {
	}

	// ------------------------------------------------------------------ Status

	public Status status() {
		return status;
	}

	public boolean isRunning() {
		return status == Status.RUNNING;
	}

	public int cycles() {
		return cycles;
	}

	public int timeouts() {
		return totalTimeouts;
	}

	public TradeMatch match() {
		return match;
	}

	public Component error() {
		return error;
	}

	/** Laufzeit des aktuellen bzw. letzten Laufs in Sekunden. */
	public double elapsedSeconds() {
		if (startedAtNanos == 0L) {
			return 0.0;
		}

		long end = status == Status.RUNNING ? System.nanoTime() : finishedAtNanos;
		return Math.max(0L, end - startedAtNanos) / 1_000_000_000.0;
	}

	/** Durchschnittliche Cycles pro Sekunde. */
	public double cyclesPerSecond() {
		double seconds = elapsedSeconds();
		return seconds <= 0.05 ? 0.0 : cycles / seconds;
	}

	// ------------------------------------------------------------------ Steuerung

	public void toggle() {
		if (isRunning()) {
			stop(Status.IDLE, null);
		} else {
			start();
		}
	}

	public void start() {
		Minecraft minecraft = Minecraft.getInstance();
		RecyclerConfig config = TradeRecycler.config();

		if (!(minecraft.gui.screen() instanceof MerchantScreen screen)) {
			return;
		}

		if (config.activeTargets().isEmpty()) {
			stop(Status.FAILED, Component.translatable("traderecycler.error.no_target"));
			return;
		}

		status = Status.RUNNING;
		match = null;
		error = null;
		cycles = 0;
		consecutiveTimeouts = 0;
		totalTimeouts = 0;
		ticksWithoutScreen = 0;
		awaitingResponse = false;
		startedAtNanos = System.nanoTime();
		finishedAtNanos = startedAtNanos;
		nextRequestAtNanos = 0L;

		// Die aktuell offenen Angebote zaehlen bereits als erster Durchlauf.
		if (evaluate(screen.getMenu().getOffers())) {
			return;
		}

		sendCycleRequest();
	}

	public void stop() {
		stop(Status.IDLE, null);
	}

	/** Setzt den Zustand zurueck, z.B. beim Schliessen des GUIs oder beim Serverwechsel. */
	public void reset() {
		status = Status.IDLE;
		awaitingResponse = false;
		match = null;
		error = null;
		cycles = 0;
		consecutiveTimeouts = 0;
		totalTimeouts = 0;
		ticksWithoutScreen = 0;
		startedAtNanos = 0L;
		finishedAtNanos = 0L;
		nextRequestAtNanos = 0L;
	}

	// ------------------------------------------------------------------ Ablauf

	/**
	 * Wird aus dem Paket-Handler heraus auf dem Main-Thread aufgerufen, nachdem der Server
	 * neue Angebote geschickt hat.
	 */
	public void onMerchantOffers(ClientboundMerchantOffersPacket packet) {
		Minecraft minecraft = Minecraft.getInstance();

		// Nach einem Cycle oeffnet das Plugin das Fenster neu: Dieses Paket gehoert dann bereits
		// zum frischen Container. Fehlt der Screen gerade, uebernimmt der Watchdog im Tick.
		if (!(minecraft.gui.screen() instanceof MerchantScreen screen)) {
			return;
		}

		// Nur Pakete des offenen Handelsfensters auswerten.
		if (packet.getContainerId() != screen.getMenu().containerId) {
			return;
		}

		if (!isRunning()) {
			return;
		}

		MerchantOffers offers = packet.getOffers();
		awaitingResponse = false;
		consecutiveTimeouts = 0;
		cycles++;

		if (evaluate(offers)) {
			return;
		}

		RecyclerConfig config = TradeRecycler.config();

		if (config.maxCycles > 0 && cycles >= config.maxCycles) {
			stop(Status.FAILED, Component.translatable("traderecycler.error.max_cycles", config.maxCycles));
			return;
		}

		if (config.cycleDelayMs <= 0) {
			// Schnellster Pfad: direkt im Paket-Handler die naechste Anfrage senden.
			sendCycleRequest();
		} else {
			nextRequestAtNanos = System.nanoTime() + config.cycleDelayMs * 1_000_000L;
		}
	}

	/** Watchdog und verzoegerte Anfragen; laeuft im Client-Tick (20 Hz). */
	public void tick() {
		if (!isRunning()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.player == null || minecraft.getConnection() == null) {
			stop(Status.IDLE, null);
			return;
		}

		if (!(minecraft.gui.screen() instanceof MerchantScreen)) {
			// Das Plugin schliesst und oeffnet den Container bei jedem Cycle neu.
			if (++ticksWithoutScreen > SCREEN_GRACE_TICKS) {
				stop(Status.IDLE, null);
			}

			return;
		}

		ticksWithoutScreen = 0;
		RecyclerConfig config = TradeRecycler.config();
		long now = System.nanoTime();

		if (awaitingResponse) {
			if (now - requestedAtNanos >= config.responseTimeoutMs * 1_000_000L) {
				consecutiveTimeouts++;
				totalTimeouts++;

				if (consecutiveTimeouts > config.maxTimeouts) {
					stop(Status.FAILED, Component.translatable("traderecycler.error.timeout"));
					return;
				}

				sendCycleRequest();
			}

			return;
		}

		if (nextRequestAtNanos != 0L && now >= nextRequestAtNanos) {
			nextRequestAtNanos = 0L;
			sendCycleRequest();
		}
	}

	/** true, wenn ein Treffer gefunden wurde und der Lauf damit beendet ist. */
	private boolean evaluate(MerchantOffers offers) {
		Optional<TradeMatch> found = OfferScanner.scan(offers, TradeRecycler.config());

		if (found.isEmpty()) {
			return false;
		}

		match = found.get();
		status = Status.FOUND;
		awaitingResponse = false;
		nextRequestAtNanos = 0L;
		finishedAtNanos = System.nanoTime();
		announce(match);
		return true;
	}

	private void sendCycleRequest() {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.player == null || minecraft.getConnection() == null) {
			stop(Status.IDLE, null);
			return;
		}

		if (!(minecraft.gui.screen() instanceof MerchantScreen screen)) {
			// Fenster wird gerade neu geoeffnet: gleich noch einmal versuchen.
			nextRequestAtNanos = System.nanoTime() + 50_000_000L;
			return;
		}

		if (!CycleRequest.send(minecraft, screen.getMenu(), TradeRecycler.config().swapSlot)) {
			stop(Status.FAILED, Component.translatable("traderecycler.error.no_slot"));
			return;
		}

		awaitingResponse = true;
		requestedAtNanos = System.nanoTime();
	}

	private void stop(Status newStatus, Component reason) {
		status = newStatus;
		awaitingResponse = false;
		nextRequestAtNanos = 0L;
		error = reason;
		finishedAtNanos = System.nanoTime();

		if (reason != null) {
			Minecraft minecraft = Minecraft.getInstance();

			if (minecraft.player != null) {
				minecraft.player.sendSystemMessage(
						Component.translatable("traderecycler.chat.prefix")
								.append(reason.copy().withStyle(ChatFormatting.RED)));
			}
		}
	}

	private void announce(TradeMatch found) {
		Minecraft minecraft = Minecraft.getInstance();
		RecyclerConfig config = TradeRecycler.config();

		if (config.soundOnMatch) {
			//? if >=26.4 {
			/*minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.5F, 0.25F));
			*///?} else {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.5F));
			//?}
		}

		if (config.chatOnMatch && minecraft.player != null) {
			Component price = found.price() < 0
					? Component.translatable("traderecycler.price.none")
					: Component.literal(String.valueOf(found.price()));

			minecraft.player.sendSystemMessage(
					Component.translatable("traderecycler.chat.prefix")
							.append(Component.translatable("traderecycler.chat.found",
									found.result().getHoverName(),
									price,
									cycles).withStyle(ChatFormatting.GREEN)));
		}
	}
}
