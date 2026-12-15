package dev.traderecycler.gui;

import dev.traderecycler.TradeRecycler;
import dev.traderecycler.config.RecyclerConfig;
import dev.traderecycler.cycle.OfferScanner;
import dev.traderecycler.cycle.TradeCycler;
import dev.traderecycler.mixin.AbstractContainerScreenAccessor;
import dev.traderecycler.mixin.ScreenWidgetsAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;

/**
 * Das Cycler-Panel neben dem Handelsfenster.
 *
 * <p>Alle Bedienelemente sind normale Vanilla-Widgets, die ueber die Fabric Screen-API an den
 * bestehenden {@link MerchantScreen} angehaengt werden. Dadurch funktionieren Fokus,
 * Tastatur-Navigation und Tooltips wie gewohnt, ohne den Screen selbst zu ersetzen.
 *
 * <p>Groesse und Position sind einstellbar: An der Titelzeile laesst sich das Panel verschieben, an
 * der Ecke unten rechts in der Groesse ziehen. Beides wird gemerkt und beim Oeffnen auf den
 * verfuegbaren Platz begrenzt, damit nichts aus dem Bild oder in das Handelsfenster ragt.
 *
 * <p>Wird das Fenster kleiner gezogen als sein Inhalt, scrollt der Bereich unter der Titelzeile.
 * Die Bedienelemente werden dabei auf das Fenster beschnitten gezeichnet; wer nicht vollstaendig
 * sichtbar ist, nimmt keine Klicks an - sonst reagierte ein Knopf an einer Stelle, an der man ihn
 * gar nicht sieht.
 *
 * <p>Gezeichnet wird das Panel bewusst selbst: Die Widgets stehen nur in {@code children} des
 * Screens, nicht in {@code renderables}. Im normalen Durchlauf kaemen sie vor
 * {@code extractContents} an die Reihe, wodurch die Items der Handelsslots darueber liegen wuerden.
 * Stattdessen ruft {@code ContainerScreenRenderMixin} nach dem Fensterinhalt
 * {@link #renderAttached} auf, das eine neue Renderschicht beginnt.
 */
public final class RecyclerPanel {
	public static final int DEFAULT_WIDTH = 160;
	public static final int MIN_WIDTH = 92;
	public static final int MAX_WIDTH = 260;
	public static final int DEFAULT_ROWS = 6;
	public static final int MIN_ROWS = 3;
	public static final int MAX_ROWS = 14;

	private static final int PAD = 6;
	private static final int GAP = 4;
	private static final int EDGE = 2;
	private static final int TITLE_HEIGHT = 13;
	private static final int GRIP_SIZE = 11;
	/** Zeilenhoehe beider Listen - die Widgets richten sich danach. */
	static final int LIST_ROW_HEIGHT = 11;
	private static final int MIN_TARGET_ROWS = 2;
	private static final int MAX_TARGET_ROWS = 8;
	private static final int MIN_PANEL_HEIGHT = 64;

	private final MerchantScreen screen;
	private final Minecraft minecraft;
	private final RecyclerConfig config;
	private final boolean multiMode;

	// Layout (absolute Bildschirmkoordinaten)
	int x;
	int y;
	int width = DEFAULT_WIDTH;
	int height;
	int searchY;
	int listY;
	int listHeight;
	int selectionY;
	int levelRowY;
	int addY;
	int targetsY;
	int targetsHeight;
	int modeY;
	int priceLabelY;
	int priceRowY;
	int actionY;
	int statusY;
	int statsY;
	int matchY;
	/** Hoehe des gesamten Inhalts; das Fenster ({@link #height}) darf kleiner sein. */
	int contentHeight;

	private int guiLeft;
	private int guiTop;
	private int dragGrabX;
	private int dragGrabY;
	private int resizeGrabX;
	private int resizeGrabY;
	private int bodyScroll;
	private final ScrollBar bodyBar = new ScrollBar();

	private PanelChromeWidget chrome;
	private EditBox searchBox;
	private EditBox minPriceBox;
	private EditBox maxPriceBox;
	private EnchantmentListWidget list;
	private Button levelMinus;
	private Button levelPlus;
	private Button modeButton;
	private Button addButton;
	private TargetListWidget targetList;
	private Button actionButton;
	private ClickBlockerWidget blocker;

	private final List<AbstractWidget> widgets = new ArrayList<>();
	/**
	 * Startet unsichtbar: Beim Oeffnen des Fensters ist die Angebotsliste noch leer, die Angebote
	 * kommen erst kurz darauf per Paket. Wuerde hier auf Verdacht eingeblendet, blitzte das Panel
	 * bei Nicht-Bibliothekaren und bereits behandelten Villagern kurz auf.
	 */
	private boolean panelVisible;

	/**
	 * Zustand, der das Neuoeffnen des Fensters durch das Server-Plugin ueberlebt: Sonst wuerde das
	 * Panel bei jedem Cycle kurz verschwinden und der Suchtext waere weg.
	 */
	private static boolean sessionVisible;
	private static String lastTitle = "";
	private static int ticksWithoutScreen;
	private static String lastSearch = "";
	private static RecyclerPanel current;

	/** So lange darf das Handelsfenster fehlen, ohne dass die Sitzung endet (Plugin oeffnet neu). */
	private static final int SESSION_GRACE_TICKS = 10;

	private RecyclerPanel(MerchantScreen screen, RecyclerConfig config) {
		this.screen = screen;
		this.minecraft = Minecraft.getInstance();
		this.config = config;
		this.multiMode = config.multiEnchantmentMode;
	}

	/** Haengt ein frisches Panel an den uebergebenen Handels-Screen. */
	public static void attach(MerchantScreen screen) {
		RecyclerConfig config = TradeRecycler.config();

		if (!config.panelEnabled) {
			return;
		}

		// Ein anderer Haendler beendet die bisherige Sitzung. Beim Neuoeffnen desselben Villagers
		// durch das Plugin bleibt der Titel gleich, die Sitzung laeuft also weiter.
		String title = screen.getTitle().getString();

		if (!title.equals(lastTitle)) {
			lastTitle = title;
			sessionVisible = false;
		}

		EnchantmentCatalog.refresh();
		RecyclerPanel panel = new RecyclerPanel(screen, config);
		panel.build();
		current = panel;
	}

	/**
	 * Zeichnet das Panel des uebergebenen Screens.
	 *
	 * <p>Wird aus {@code ContainerScreenRenderMixin} gerufen, also nach dem Inhalt des
	 * Handelsfensters. {@code nextStratum()} beginnt eine neue Renderschicht - damit liegt das
	 * Panel ueber den Items der Handelsslots. Tooltips bekommen danach ihre eigene Schicht und
	 * bleiben weiterhin oben.
	 */
	public static void renderAttached(Screen screen, GuiGraphicsExtractor graphics,
			int mouseX, int mouseY, float delta) {
		RecyclerPanel panel = current;

		if (panel == null || panel.screen != screen || !panel.panelVisible) {
			return;
		}

		graphics.nextStratum();

		// Rahmen, Titelzeile und Anfasser scrollen nicht mit.
		renderWidget(panel.chrome, graphics, mouseX, mouseY, delta);

		graphics.enableScissor(panel.x + 1, panel.bodyTop(), panel.x + panel.width - 1, panel.bodyBottom());

		for (AbstractWidget widget : panel.widgets) {
			if (widget != panel.chrome) {
				renderWidget(widget, graphics, mouseX, mouseY, delta);
			}
		}

		graphics.disableScissor();

		// Die Leiste liegt im rechten Rand des Panels, ausserhalb des beschnittenen Bereichs.
		panel.bodyBar.render(graphics, panel.x + panel.width - 1, panel.bodyTop(),
				panel.bodyBarHeight(), panel.height, panel.contentHeight, panel.bodyScroll);
	}

	private static void renderWidget(AbstractWidget widget, GuiGraphicsExtractor graphics,
			int mouseX, int mouseY, float delta) {
		//? if >=26.4 {
		/*widget.extractRenderState(graphics);
		*///?} else {
		widget.extractRenderState(graphics, mouseX, mouseY, delta);
		//?}
	}

	private static void setWidgetVisible(AbstractWidget widget, boolean visible) {
		//? if >=26.4 {
		/*widget.setVisible(visible);
		*///?} else {
		widget.visible = visible;
		//?}
	}

	/**
	 * Haelt den Sitzungszustand nach.
	 *
	 * <p>Das Server-Plugin schliesst und oeffnet das Handelsfenster bei jedem Cycle neu. Waehrend
	 * dieser Luecke soll die Sitzung nicht enden, sonst wuerde das Panel bei jedem Cycle
	 * verschwinden und neu erscheinen. Erst eine laengere Pause ohne Handelsfenster beendet sie.
	 */
	public static void sessionTick(boolean merchantScreenOpen) {
		if (merchantScreenOpen) {
			ticksWithoutScreen = 0;
			return;
		}

		if (sessionVisible && ++ticksWithoutScreen > SESSION_GRACE_TICKS) {
			sessionVisible = false;
			lastTitle = "";
		}
	}

	int contentWidth() {
		return width - 2 * PAD;
	}

	/** Groesste Verschiebung des Inhalts im Fenster. */
	int maxBodyScroll() {
		return Math.max(0, contentHeight - height);
	}

	/** Obere Kante des scrollenden Bereichs - direkt unter der Titelzeile. */
	int bodyTop() {
		return y + TITLE_HEIGHT;
	}

	/** Untere Kante des scrollenden Bereichs. */
	int bodyBottom() {
		return y + height - 1;
	}

	/**
	 * Laenge der Leiste des Panelkoerpers.
	 *
	 * <p>Sie endet oberhalb des Anfassers, sonst lagen beide im selben Streifen am rechten Rand und
	 * der Anfasser waere kaum zu treffen.
	 */
	int bodyBarHeight() {
		return Math.max(1, bodyBottom() - bodyTop() - GRIP_SIZE);
	}

	/** Bildschirmposition einer Layoutzeile, also mit Scrollversatz. */
	int viewY(int layoutY) {
		return layoutY - bodyScroll;
	}

	boolean bodyScrolls() {
		return maxBodyScroll() > 0;
	}

	boolean multiMode() {
		return multiMode;
	}

	// ------------------------------------------------------------------ Aufbau

	private void build() {
		createWidgets();
		measureGeometry(true);
		applyLayout();
		registerEvents();
		updateVisibility();
	}

	/** Legt alle Bedienelemente an; ihre Geometrie setzt {@link #applyLayout()}. */
	private void createWidgets() {
		chrome = new PanelChromeWidget(this);
		add(chrome);

		searchBox = new EditBox(minecraft.font, 0, 0, MIN_WIDTH, 12,
				Component.translatable("traderecycler.panel.search"));
		searchBox.setMaxLength(48);
		searchBox.setHint(Component.translatable("traderecycler.panel.search"));
		searchBox.setValue(lastSearch);
		add(searchBox);

		list = new EnchantmentListWidget(0, 0, MIN_WIDTH, LIST_ROW_HEIGHT, this::onSelect);
		list.setSelectedId(config.enchantmentId);
		list.setFilter(lastSearch);
		list.scrollToSelection();
		add(list);

		searchBox.setResponder(value -> {
			lastSearch = value;
			list.setFilter(value);
		});

		levelMinus = Button.builder(Component.literal("-"), button -> changeLevel(-1))
				.size(12, 12)
				.build();
		levelMinus.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.level")));
		add(levelMinus);

		levelPlus = Button.builder(Component.literal("+"), button -> changeLevel(1))
				.size(12, 12)
				.build();
		levelPlus.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.level")));
		add(levelPlus);

		modeButton = Button.builder(modeLabel(), button -> toggleMode())
				.size(MIN_WIDTH, 12)
				.build();
		modeButton.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.mode")));
		add(modeButton);

		minPriceBox = priceBox(Component.translatable("traderecycler.panel.price_min"), config.minPrice);
		add(minPriceBox);

		maxPriceBox = priceBox(Component.translatable("traderecycler.panel.price_max"), config.maxPrice);
		add(maxPriceBox);

		minPriceBox.setResponder(value -> {
			config.minPrice = Math.clamp(parseOr(value, config.minPrice), 0, 64);
			config.markDirty();
		});
		maxPriceBox.setResponder(value -> {
			config.maxPrice = Math.clamp(parseOr(value, config.maxPrice), 0, 64);
			config.markDirty();
		});

		if (multiMode) {
			addButton = Button.builder(Component.translatable("traderecycler.panel.add"),
							button -> addCurrentTarget())
					.size(MIN_WIDTH, 12)
					.build();
			addButton.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.add")));
			add(addButton);

			targetList = new TargetListWidget(0, 0, MIN_WIDTH, LIST_ROW_HEIGHT, config, this::editTarget);
			targetList.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.targets")));
			add(targetList);
		}

		actionButton = Button.builder(actionLabel(), button -> TradeCycler.INSTANCE.toggle())
				.size(MIN_WIDTH, 14)
				.build();
		actionButton.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.action")));
		add(actionButton);

		// Zuletzt: faengt Klicks im Panelbereich ab, damit sie nicht als Klick neben das
		// Handelsfenster gewertet werden (dort wuerde ein gehaltenes Item fallengelassen).
		blocker = new ClickBlockerWidget(this);
		add(blocker);
	}

	/**
	 * Berechnet Breite, Listenhoehe und alle Zeilenpositionen.
	 *
	 * @param place true beim ersten Aufbau - dann wird auch die Panelposition bestimmt
	 */
	private void measureGeometry(boolean place) {
		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) screen;
		guiLeft = accessor.traderecycler$leftPos();
		guiTop = accessor.traderecycler$topPos();
		int guiWidth = accessor.traderecycler$imageWidth();
		int guiHeight = accessor.traderecycler$imageHeight();

		// Neben dem Handelsfenster wird die eingestellte Breite auf den freien Platz begrenzt,
		// damit das Panel nicht in das Fenster ragt. Frei platziert gilt nur der Bildschirmrand.
		int leftSpace = guiLeft - GAP - EDGE;
		int rightSpace = screen.width - (guiLeft + guiWidth) - GAP - EDGE;
		boolean useLeft = leftSpace >= rightSpace;
		int available = config.customPosition
				? screen.width - 2 * EDGE
				: Math.max(leftSpace, rightSpace);
		width = Math.clamp(Math.min(config.panelWidth, available), MIN_WIDTH, MAX_WIDTH);

		// Der Inhalt ergibt sich aus der eingestellten Zeilenzahl, das Fenster darf kleiner sein -
		// dann scrollt der Bereich unter der Titelzeile.
		int rows = Math.clamp(config.panelRows, MIN_ROWS, MAX_ROWS);
		listHeight = rows * LIST_ROW_HEIGHT;
		contentHeight = measureRows(listHeight, targetRowsFor(rows), true);

		int maxHeight = Math.min(contentHeight, screen.height - 2 * EDGE);
		int wantedHeight = config.panelHeight > 0 ? config.panelHeight : contentHeight;
		height = Math.clamp(wantedHeight, Math.min(MIN_PANEL_HEIGHT, maxHeight), maxHeight);
		bodyScroll = Math.clamp(bodyScroll, 0, maxBodyScroll());

		if (place) {
			if (config.customPosition) {
				x = guiLeft + config.panelOffsetX;
				y = guiTop + config.panelOffsetY;
			} else {
				x = useLeft ? guiLeft - GAP - width : guiLeft + guiWidth + GAP;
				y = guiTop + (guiHeight - height) / 2;
			}
		}

		x = Math.clamp(x, EDGE, Math.max(EDGE, screen.width - width - EDGE));
		y = Math.clamp(y, EDGE, Math.max(EDGE, screen.height - height - EDGE));

		// Die in measureRows() gesetzten Offsets sind relativ; jetzt auf die Panelposition schieben.
		shiftRows(y);
	}

	/**
	 * Zeilen der Zielliste zur Zeilenzahl der Verzauberungsliste.
	 *
	 * <p>Damit waechst beim Groesserziehen nicht nur die obere Liste: Die Zielliste bekommt etwa
	 * die halbe Laenge, bleibt aber immer bedienbar gross.
	 */
	private static int targetRowsFor(int rows) {
		return Math.clamp(rows / 2, MIN_TARGET_ROWS, MAX_TARGET_ROWS);
	}

	/** Inhaltshoehe, die eine bestimmte Zeilenzahl ergeben wuerde. */
	private int contentHeightFor(int rows) {
		return measureRows(rows * LIST_ROW_HEIGHT, targetRowsFor(rows), false);
	}

	/** Groesste Zeilenzahl, deren Inhalt noch in die gewuenschte Hoehe passt. */
	private int rowsForHeight(int wantedHeight) {
		for (int rows = MAX_ROWS; rows > MIN_ROWS; rows--) {
			if (contentHeightFor(rows) <= wantedHeight) {
				return rows;
			}
		}

		return MIN_ROWS;
	}

	/**
	 * Berechnet die Gesamthoehe des Panels.
	 *
	 * <p>Nur mit {@code commit} werden die Zeilenfelder gesetzt. Zum blossen Ausrechnen - etwa fuer
	 * die Resthoehe beim Ziehen an der Ecke - muss das unterbleiben: Die Felder waeren danach
	 * wieder relativ, waehrend das Panel absolute Koordinaten erwartet, und die Beschriftungen
	 * landeten am oberen Bildschirmrand.
	 */
	private int measureRows(int listSize, int targetRows, boolean commit) {
		int cursor = 4 + 11;
		int search = cursor;
		cursor += 14;
		int listTop = cursor;
		cursor += listSize + 4;
		int selection = cursor;
		cursor += 11;
		int levelRow = cursor;
		cursor += 14;
		int mode = cursor;
		cursor += 14;
		int priceLabel = cursor;
		cursor += 10;
		int priceRow = cursor;
		cursor += 16;

		// Erst kommen Verzauberung, Stufe und Preis - der Knopf darunter nimmt genau diese
		// Einstellungen in die Liste auf.
		int add = 0;
		int targets = 0;
		int targetsSize = 0;

		if (multiMode) {
			add = cursor;
			cursor += 14;
			targets = cursor;
			targetsSize = targetRows * LIST_ROW_HEIGHT;
			cursor += targetsSize + 4;
		}

		int action = cursor;
		cursor += 18;
		int status = cursor;
		cursor += 10;
		int stats = cursor;
		cursor += 11;
		int match = cursor;
		cursor += 20;

		if (commit) {
			searchY = search;
			listY = listTop;
			selectionY = selection;
			levelRowY = levelRow;
			modeY = mode;
			priceLabelY = priceLabel;
			priceRowY = priceRow;
			addY = add;
			targetsY = targets;
			targetsHeight = targetsSize;
			actionY = action;
			statusY = status;
			statsY = stats;
			matchY = match;
		}

		// Etwas Luft unten, damit die letzte Zeile nicht am Rahmen und am Anfasser klebt.
		return cursor + 6;
	}

	private void shiftRows(int delta) {
		searchY += delta;
		listY += delta;
		selectionY += delta;
		levelRowY += delta;
		modeY += delta;
		priceLabelY += delta;
		priceRowY += delta;
		actionY += delta;
		statusY += delta;
		statsY += delta;
		matchY += delta;

		if (multiMode) {
			addY += delta;
			targetsY += delta;
		}
	}

	/** Setzt jedes Bedienelement auf seinen Platz in der aktuellen Geometrie. */
	private void applyLayout() {
		int content = contentWidth();
		int priceBoxWidth = (content - 8) / 2;
		int left = x + PAD;

		place(chrome, x, y, width, height);
		place(searchBox, left, viewY(searchY), content, 12);
		place(list, left, viewY(listY), content, listHeight);
		place(levelMinus, left + content - 42, viewY(levelRowY), 12, 12);
		place(levelPlus, left + content - 12, viewY(levelRowY), 12, 12);
		place(modeButton, left, viewY(modeY), content, 12);
		place(minPriceBox, left, viewY(priceRowY), priceBoxWidth, 12);
		place(maxPriceBox, left + content - priceBoxWidth, viewY(priceRowY), priceBoxWidth, 12);

		if (multiMode) {
			place(addButton, left, viewY(addY), content, 12);
			place(targetList, left, viewY(targetsY), content, targetsHeight);
		}

		place(actionButton, left, viewY(actionY), content, 14);
		place(blocker, x, y, width, height);
		applyWidgetState();
	}

	/**
	 * Setzt Sichtbarkeit und Bedienbarkeit aller Elemente.
	 *
	 * <p>Was im gescrollten Fenster nur teilweise zu sehen ist, wird beschnitten gezeichnet, nimmt
	 * aber keine Klicks an.
	 */
	private void applyWidgetState() {
		for (AbstractWidget widget : widgets) {
			setWidgetVisible(widget, panelVisible);
			widget.active = panelVisible && fullyVisible(widget);
		}
	}

	private boolean fullyVisible(AbstractWidget widget) {
		if (widget == chrome || widget == blocker) {
			return true;
		}

		return widget.getY() >= bodyTop() && widget.getBottom() <= bodyBottom();
	}

	/** Groesse zuerst: {@code EditBox} rechnet seine Textposition erst in {@code setX} neu. */
	private static void place(AbstractWidget widget, int x, int y, int width, int height) {
		widget.setSize(width, height);
		widget.setX(x);
		widget.setY(y);
	}

	private EditBox priceBox(Component title, int value) {
		EditBox box = new EditBox(minecraft.font, 0, 0, 40, 12, title);
		box.setMaxLength(2);
		box.setValue(String.valueOf(value));
		box.setTooltip(Tooltip.create(Component.translatable("traderecycler.tooltip.price")));
		return box;
	}

	private void add(AbstractWidget widget) {
		setWidgetVisible(widget, false);
		widget.active = false;
		widgets.add(widget);
		ScreenWidgetsAccessor accessor = (ScreenWidgetsAccessor) screen;
		accessor.traderecycler$children().add(widget);
		accessor.traderecycler$narratables().add(widget);
	}

	private void registerEvents() {
		ScreenEvents.afterTick(screen).register(ignored -> {
			updateVisibility();

			if (panelVisible) {
				actionButton.setMessage(actionLabel());
			}
		});

		// Kein reset(): Das Plugin oeffnet das Fenster nach jedem Cycle neu, der Lauf soll das
		// ueberleben. Beendet wird er im Tick des Cyclers, wenn kein Handelsfenster zurueckkommt.
		ScreenEvents.remove(screen).register(ignored -> {
			if (current == this) {
				current = null;
			}

			config.save();
		});

		// AbstractContainerScreen#mouseScrolled reicht Scrollen nicht an die Kind-Widgets weiter,
		// deshalb werden die Listen hier direkt bedient.
		ScreenMouseEvents.allowMouseScroll(screen).register((ignored, mouseX, mouseY, horizontal, vertical) -> {
			if (!panelVisible) {
				return true;
			}

			for (AbstractWidget widget : widgets) {
				if (widget.mouseScrolled(mouseX, mouseY, horizontal, vertical)) {
					return false;
				}
			}

			// Sonst scrollt der Panelkoerper selbst, sofern er nicht ganz hineinpasst.
			if (bodyScrolls() && mouseX >= x && mouseX < x + width
					&& mouseY >= bodyTop() && mouseY < bodyBottom()) {
				setBodyScroll(bodyScroll - (int) Math.signum(vertical) * LIST_ROW_HEIGHT);
				return false;
			}

			return true;
		});
	}

	// ------------------------------------------------------------------ Verschieben

	/** Merkt sich den Greifpunkt innerhalb des Panels. */
	void beginDrag(double mouseX, double mouseY) {
		dragGrabX = (int) Math.round(mouseX) - x;
		dragGrabY = (int) Math.round(mouseY) - y;
	}

	/** Verschiebt das Panel so, dass der Greifpunkt unter dem Mauszeiger bleibt. */
	void dragTo(double mouseX, double mouseY) {
		int newX = Math.clamp((int) Math.round(mouseX) - dragGrabX, EDGE,
				Math.max(EDGE, screen.width - width - EDGE));
		int newY = Math.clamp((int) Math.round(mouseY) - dragGrabY, EDGE,
				Math.max(EDGE, screen.height - height - EDGE));
		moveTo(newX, newY);
	}

	/** Uebernimmt die verschobene Position in die Konfiguration. */
	void endDrag() {
		config.customPosition = true;
		config.panelOffsetX = x - guiLeft;
		config.panelOffsetY = y - guiTop;
		config.markDirty();
	}

	private void moveTo(int newX, int newY) {
		int deltaX = newX - x;
		int deltaY = newY - y;

		if (deltaX == 0 && deltaY == 0) {
			return;
		}

		x = newX;
		y = newY;
		shiftRows(deltaY);

		for (AbstractWidget widget : widgets) {
			widget.setX(widget.getX() + deltaX);
			widget.setY(widget.getY() + deltaY);
		}
	}

	// ------------------------------------------------------------------ Panelkoerper scrollen

	private void setBodyScroll(int value) {
		int clamped = Math.clamp(value, 0, maxBodyScroll());

		if (clamped != bodyScroll) {
			bodyScroll = clamped;
			applyLayout();
		}
	}

	/** Greift die Leiste des Panelkoerpers. */
	void grabBodyBar(double mouseY) {
		setBodyScroll(bodyBar.grab(mouseY, bodyTop(), bodyBarHeight(),
				height, contentHeight, bodyScroll));
	}

	void dragBodyBar(double mouseY) {
		setBodyScroll(bodyBar.drag(mouseY, bodyTop(), bodyBarHeight(),
				height, contentHeight, bodyScroll));
	}

	void releaseBodyBar() {
		bodyBar.stop();
	}

	// ------------------------------------------------------------------ Groesse aendern

	/** Merkt sich, wo innerhalb der Ecke unten rechts angefasst wurde. */
	void beginResize(double mouseX, double mouseY) {
		resizeGrabX = (int) Math.round(mouseX) - (x + width);
		resizeGrabY = (int) Math.round(mouseY) - (y + height);
	}

	/**
	 * Zieht Breite und Hoehe mit dem Mauszeiger.
	 *
	 * <p>Nach unten wachsen die Listen, bis sie ihre Hoechstlaenge erreichen - im Mehrfach-Modus
	 * auch die Zielliste. Nach oben schrumpfen sie bis zur Mindestlaenge; danach wird das Fenster
	 * kleiner als sein Inhalt und der Panelkoerper scrollt.
	 */
	void resizeTo(double mouseX, double mouseY) {
		int wantedWidth = Math.clamp((int) Math.round(mouseX) - resizeGrabX - x, MIN_WIDTH, MAX_WIDTH);
		int wantedHeight = (int) Math.round(mouseY) - resizeGrabY - y;
		// Beide Listen wachsen mit, deshalb wird die passende Zeilenzahl gesucht statt gerechnet.
		int wantedRows = rowsForHeight(wantedHeight);
		int wantedWindow = Math.max(MIN_PANEL_HEIGHT, wantedHeight);

		if (wantedWidth == config.panelWidth && wantedRows == config.panelRows
				&& wantedWindow == config.panelHeight) {
			return;
		}

		config.panelWidth = wantedWidth;
		config.panelRows = wantedRows;
		config.panelHeight = wantedWindow;
		measureGeometry(false);
		applyLayout();
	}

	void endResize() {
		// Sicherheitshalber noch einmal sauber setzen, damit nach dem Loslassen garantiert alles
		// an seinem Platz sitzt.
		measureGeometry(false);
		applyLayout();
		config.markDirty();
	}

	// ------------------------------------------------------------------ Zustand

	private void updateVisibility() {
		MerchantOffers offers = screen.getMenu().getOffers();
		boolean hasOffers = !offers.isEmpty();

		if (hasOffers && OfferScanner.hasEnchantedBookTrade(offers)) {
			sessionVisible = true;
		}

		// Das Plugin verweigert Villager, mit denen schon gehandelt wurde. Es prueft dafuer
		// villager.getVillagerExperience() > 0 - clientseitig ist das die Haendlererfahrung
		// aus dem Angebotspaket.
		boolean traded = config.hideWhenTraded && screen.getMenu().getTraderXp() > 0;

		// Ohne Angebote ist noch nichts entschieden: Dann bleibt das Panel aus, statt auf Verdacht
		// aufzublitzen. sessionVisible ueberbrueckt nur das Neuoeffnen durch das Plugin.
		boolean judged = hasOffers || sessionVisible;

		boolean show = config.panelEnabled
				&& judged
				&& !traded
				&& (!config.onlyWithBookTrades || sessionVisible);

		if (show == panelVisible) {
			return;
		}

		panelVisible = show;
		applyWidgetState();

		if (!show && TradeCycler.INSTANCE.isRunning()) {
			TradeCycler.INSTANCE.stop();
		}
	}

	private void onSelect(EnchantmentCatalog.Entry entry) {
		config.enchantmentId = entry.id().toString();
		config.level = Math.clamp(config.level, 1, entry.maxLevel());
		config.markDirty();
	}

	private void addCurrentTarget() {
		config.addTarget(config.enchantmentId, config.level,
				Math.clamp(parseOr(minPriceBox.getValue(), config.minPrice), 0, 64),
				Math.clamp(parseOr(maxPriceBox.getValue(), config.maxPrice), 0, 64));
	}

	/** Laedt einen Eintrag der Zielliste zum Bearbeiten zurueck in die Felder. */
	private void editTarget(RecyclerConfig.Target target) {
		config.enchantmentId = target.id;
		config.level = target.level;
		config.markDirty();
		list.setSelectedId(target.id);
		list.scrollToSelection();
		minPriceBox.setValue(String.valueOf(target.minPrice(config)));
		maxPriceBox.setValue(String.valueOf(target.maxPrice(config)));
	}

	private void changeLevel(int delta) {
		int max = EnchantmentCatalog.maxLevel(config.enchantmentId);
		config.level = Math.clamp(config.level + delta, 1, max);
		config.markDirty();
	}

	private void toggleMode() {
		config.exactLevel = !config.exactLevel;
		config.markDirty();
		modeButton.setMessage(modeLabel());
	}

	private Component modeLabel() {
		return config.exactLevel
				? Component.translatable("traderecycler.panel.mode_exact")
				: Component.translatable("traderecycler.panel.mode_min");
	}

	private Component actionLabel() {
		return TradeCycler.INSTANCE.isRunning()
				? Component.translatable("traderecycler.panel.stop")
				: Component.translatable("traderecycler.panel.start");
	}

	private static int parseOr(String text, int fallback) {
		if (text == null || text.isBlank()) {
			return 0;
		}

		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	// ------------------------------------------------------------------ Zugriff fuer das Chrome-Widget

	RecyclerConfig config() {
		return config;
	}

	Minecraft minecraft() {
		return minecraft;
	}

	static int padding() {
		return PAD;
	}

	static int titleHeight() {
		return TITLE_HEIGHT;
	}

	static int gripSize() {
		return GRIP_SIZE;
	}
}
