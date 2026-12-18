# TradeRecycler

Client-side Fabric mod for **Minecraft 26.2, 26.3, 26.4 and 26.4.1** that adds a trade-cycling panel to the left of the
villager trading screen. Built with [Stonecutter](https://stonecutter.kikugie.dev/) so more game
versions can be added later.

> **Server Requirement:** TradeRecycler is a client-side mod that **depends on the server plugin
> [TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** being installed on the server. Without
> TradeCycle on the server, villagers will not cycle their trades.

*Deutsche Fassung unten / German version below.*

---

## English

### What it does

When you open a villager (librarian) trading screen, a panel appears to the **left** of the vanilla
GUI:

* **Search box + enchantment list** — every enchantment of the connected server/world, including
  datapack enchantments.
* **Level** — the wanted level, with `at least` / `exactly` mode.
* **Multi enchantment mode** (optional, enable it in the config) — an *Add to list* button puts the
  selected enchantment together with its level **and its own price range** into a list of wanted
  entries. A trade counts as a hit as soon as it matches **any** entry, each judged by its own
  range. Click an entry to load it back into the fields, click the `x` to remove it; the list is
  saved. Adding an entry that is already listed with the same level just updates its price range.
* **Price** — minimum and maximum emerald price of the trade (0–64).
* **Start cycling / Stop** — the single control that runs the cycle loop until a matching trade
  appears. There are no hotkeys; everything happens through this button.
* **Status** — state, cycle counter, cycles per second, the found trade and its price.

The panel only shows up for merchants that offer enchanted books (configurable), so normal
villagers keep their unchanged screen. It also hides itself for villagers you have already traded
with, because the server refuses to cycle those.

Drag the panel by its **title bar** to move it, and by the **grip in its bottom right corner** to
resize it. Position and size are remembered — the position relative to the trading window, so it
stays put across resolutions. Width and row count can also be set with sliders in the config, and
*Reset panel position and size* puts everything back to the defaults.

Next to the trading window the width is capped to the free space so the panel never overlaps it,
and the row count is capped to what fits on screen.

### How the cycling works

The target server must run the **[TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** server plugin, which re-rolls a
villager's trades from an `InventoryClickEvent` of type `SWAP_OFFHAND` — the container click the
vanilla client sends when the offhand key (`F`) is pressed **inside** an open trading screen while
the cursor hovers a slot. That is a different packet from the offhand swap outside of GUIs.

TradeRecycler reproduces exactly that click: a `ServerboundContainerClickPacket` with
`ContainerInput.SWAP` and the offhand as the button, targeting a player inventory slot (an empty one
by default). It is sent as a plain packet without the client-side prediction, so no item visibly
jumps around while cycling — the plugin cancels the event anyway. Then the mod waits for the
server's `ClientboundMerchantOffersPacket` answer.

The plugin re-opens the trading window after every successful cycle, so the screen is replaced each
time. The mod is built for that: a run survives the window being closed and re-opened, and the panel
keeps its search text and stays visible across the rebuild.

The loop is strictly **packet-driven**:

1. Send one cycle request.
2. Wait for the server's new offer list — never send a second request while one is in flight.
3. Scan the offers, and either stop on a match or send the next request immediately.

That means the loop runs as fast as the server answers (no fixed tick delay) while still being
impossible to desync: no offer list can be skipped, scanned twice or scanned half-updated. A
watchdog in the client tick only re-sends when an answer never arrives (`responseTimeoutMs`), and
gives up after `maxTimeouts` consecutive misses.

### Controls

Cycling is started and stopped **only** with the *Start cycling* / *Stop* button in the panel. The
mod binds no hotkeys, so the offhand key keeps its vanilla behaviour inside the screen.

> **Important:** without the plugin, that click is an ordinary offhand swap — the server would
> really swap your offhand with that inventory slot. Only use the mod on a server that handles the
> click as a cycle request.
>
> TradeCycle refuses to cycle a villager you have already traded with (`VILLAGER_LOCKED`) and one
> without a profession. In that case no new offers arrive and the run stops with a timeout.

### Installation

1. **Server:** Make sure the server has the **[TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** plugin installed.
2. **Client:** Install [Fabric Loader](https://fabricmc.net/use/) `0.20.1+` for Minecraft `26.2`, `26.3`, `26.4` or `26.4.1`.
3. Put [Fabric API](https://modrinth.com/mod/fabric-api) into `mods/` (`0.161.0+26.2`,
   `0.169.4+26.3`, `0.169.4+26.4` or `0.170.0+26.4.1`).
4. Put the TradeRecycler jar for your game version from [Releases](https://github.com/XCraftTM/TradeRecycler/releases) into `mods/` (`TradeRecycler-26.2-<version>.jar`,
   `TradeRecycler-26.3-<version>.jar`, `TradeRecycler-26.4-<version>.jar` or `TradeRecycler-26.4.1-<version>.jar`).
5. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) for the settings screen (`20.0.2` on
   26.2, `21.0.3` on 26.3, `22.0.0-rc.1` on 26.4, `22.0.0-rc.2` on 26.4.1).

TradeRecycler itself is installed **client-side only**, but it **requires the [TradeCycle](https://modrinth.com/plugin/tradecycle/versions) plugin on the server**.

### Configuration

With Mod Menu installed, every option has a settings screen, grouped into *Panel*, *Search*,
*Cycling* and *Feedback* (including the *Reset panel position* and *Clear enchantment list*
buttons). Without it, edit `config/traderecycler.json`, which is
written automatically:

| Key | Default | Meaning |
| --- | --- | --- |
| `panelEnabled` | `true` | show the panel at all |
| `onlyWithBookTrades` | `true` | only show it for merchants selling enchanted books |
| `hideWhenTraded` | `true` | hide the panel for villagers that were already traded with |
| `multiEnchantmentMode` | `false` | search for several enchantments at once |
| `targets` | `[]` | the wanted entries of the multi mode (`id`, `level`, optional `minPrice` / `maxPrice`) |
| `enchantmentId` | `minecraft:mending` | wanted enchantment (single mode) |
| `level` | `1` | wanted level (single mode) |
| `exactLevel` | `false` | `true` = exact level, `false` = at least |
| `minPrice` / `maxPrice` | `1` / `64` | emerald price range (default for entries without their own) |
| `requireEmeraldPrice` | `true` | skip trades that are not paid in emeralds |
| `cycleDelayMs` | `0` | extra pause between cycles; `0` = as fast as the server answers |
| `responseTimeoutMs` | `1500` | re-send a request after this long without an answer |
| `maxTimeouts` | `5` | consecutive timeouts before the run stops |
| `maxCycles` | `0` | stop after this many cycles (`0` = unlimited) |
| `swapSlot` | `-1` | inventory slot (0–35) used for the cycle click; `-1` picks an empty one |
| `customPosition` | `false` | true once the panel was dragged somewhere |
| `panelOffsetX` / `panelOffsetY` | `0` | dragged position, relative to the trading window |
| `panelWidth` | `160` | panel width in pixels (92–260) |
| `panelRows` | `6` | visible rows of the enchantment list (3–14) |
| `soundOnMatch` / `chatOnMatch` | `true` | feedback on a match |

If your server rate-limits the cycle command, raise `cycleDelayMs` (for example `50`).

### Building

```bash
./gradlew build
```

This also runs the unit tests for the offer scanner. The jars land in `versions/<version>/build/libs/`. To start a development client:

```bash
./gradlew :26.2:runClient   # or :26.3:runClient / :26.4:runClient / :26.4.1:runClient
```

### Adding another Minecraft version

1. Add the version in `settings.gradle.kts` (`versions("26.2", "26.3", "26.4")`).
2. Create `versions/26.4/gradle.properties` with that version's `minecraft_version`,
   `loader_version`, `fabric_api_version` and `java_version`.
3. Switch the active version with `stonecutter.active("...")` in `stonecutter.gradle.kts` or the
   generated Gradle task, and guard version-specific code with Stonecutter comments:

```java
//? if >=26.3 {
/*newApiCall();
*///?} else
oldApiCall();
```

### Project layout

```
settings.gradle.kts      Stonecutter version tree
stonecutter.gradle.kts   active version (controller)
build.gradle.kts         build script applied to every version
versions/<version>/      per-version properties (26.2, 26.3, 26.4, 26.4.1)
src/main/java/dev/traderecycler/
  TradeRecycler.java     client entrypoint, event registration
  config/                JSON config + Mod Menu settings screen
  cycle/                 packet-driven cycle loop + offer scanning (covered by unit tests)
  gui/                   panel, enchantment list, theme
  mixin/                 merchant offer hook, panel render pass, container screen accessors
```

The panel draws itself in a render pass of its own: its widgets live in the screen's `children`
(for input) but not in `renderables`. A mixin renders them right after `extractContents` and opens a
new stratum with `nextStratum()`. Without that, the items in the trade slots would be drawn over the
panel, because within one stratum items are rendered after flat elements. Tooltips get their own
stratum afterwards and therefore still appear on top.

Note: since Minecraft 26.x ships deobfuscated, the build needs no mappings.

---

## Deutsch

> **Voraussetzung auf dem Server:** TradeRecycler ist eine Client-Mod, die **abhängig vom Server-Plugin
> [TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** ist. Ohne das TradeCycle-Plugin auf dem
> Server werden keine Angebote neu ausgewürfelt.

### Was die Mod macht

Beim Öffnen eines Villager-Handelsfensters (Bibliothekar) erscheint **links** neben der Vanilla-GUI
ein Panel:

* **Suchfeld + Verzauberungsliste** — alle Verzauberungen der Welt bzw. des Servers, auch aus
  Datapacks.
* **Stufe** — gewünschte Stufe, wahlweise `mindestens` oder `genau`.
* **Mehrfach-Modus** (optional, in der Konfiguration einschaltbar) — ein Knopf *Zur Liste* nimmt die
  gewählte Verzauberung samt Stufe **und eigener Preisspanne** in eine Zielliste auf. Ein Angebot
  zählt als Treffer, sobald es zu **irgendeinem** Eintrag passt — jeder mit seiner eigenen Spanne.
  Klick auf einen Eintrag lädt ihn zurück in die Felder, Klick auf das `x` entfernt ihn; die Liste
  wird gespeichert. Ein bereits vorhandener Eintrag derselben Stufe bekommt einfach die neue Spanne.
* **Preis** — minimaler und maximaler Smaragdpreis (0–64).
* **Cyclen starten / Stoppen** — der einzige Schalter; läuft, bis ein passendes Angebot
  erscheint. Es gibt keine Hotkeys, alles passiert über diesen Knopf.
* **Status** — Zustand, Anzahl Cycles, Cycles pro Sekunde, gefundenes Angebot samt Preis.

Das Panel erscheint nur bei Händlern, die verzauberte Bücher anbieten (einstellbar) — normale
Villager behalten ihr unverändertes Fenster. Bei Villagern, mit denen bereits gehandelt wurde,
blendet es sich ebenfalls aus, weil der Server diese nicht mehr cycelt.

Verschieben lässt sich das Panel an der **Titelzeile**, in der Größe ziehen am **Anfasser in der
Ecke unten rechts**. Position und Größe werden gemerkt — die Position relativ zum Handelsfenster,
damit sie über Auflösungen hinweg sitzt. Breite und Zeilenzahl lassen sich auch über Regler in der
Konfiguration setzen, *Panelposition und -größe zurücksetzen* stellt alles auf die Standardwerte.

Neben dem Handelsfenster wird die Breite auf den freien Platz begrenzt, damit das Panel nie
überlappt, und die Zeilenzahl auf das, was auf den Bildschirm passt.

### Wie das Cyclen funktioniert

Auf dem Zielserver muss das Server-Plugin **[TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** laufen. Das Plugin würfelt die
Angebote neu, sobald ein `InventoryClickEvent` vom Typ `SWAP_OFFHAND` eintrifft — also der
Container-Klick, den der Vanilla-Client beim Druck der Offhand-Taste (`F`) **im geöffneten**
Handelsfenster schickt, während der Mauszeiger über einem Slot steht. Das ist ein anderes Paket als
der Offhand-Tausch außerhalb von GUIs.

TradeRecycler bildet genau diesen Klick nach: ein `ServerboundContainerClickPacket` mit
`ContainerInput.SWAP` und der Offhand als Knopf, gerichtet auf einen Inventarslot (standardmäßig
einen leeren). Es wird als reines Paket ohne lokale Vorhersage verschickt, damit beim Cyclen kein
Item sichtbar hin- und herspringt — das Plugin bricht das Event ohnehin ab. Danach wartet die Mod
auf die Antwort (`ClientboundMerchantOffersPacket`).

Das Plugin öffnet das Handelsfenster nach jedem erfolgreichen Cycle neu, der Screen wird also jedes
Mal ersetzt. Die Mod ist darauf ausgelegt: Ein Lauf übersteht das Schließen und Neuöffnen, und das
Panel behält Suchtext und Sichtbarkeit über den Neuaufbau hinweg.

Die Schleife ist streng **paketgetrieben**:

1. Eine Cycle-Anfrage senden.
2. Auf die neue Angebotsliste warten — es ist nie mehr als eine Anfrage unterwegs.
3. Angebote scannen und entweder bei einem Treffer stoppen oder sofort die nächste Anfrage senden.

Dadurch läuft die Schleife so schnell wie der Server antwortet (keine feste Tick-Pause) und kann
trotzdem nicht aus dem Tritt geraten: Keine Angebotsliste wird übersprungen, doppelt oder halb
aktualisiert gewertet. Ein Watchdog im Client-Tick sendet nur dann erneut, wenn eine Antwort
ausbleibt (`responseTimeoutMs`), und bricht nach `maxTimeouts` Fehlversuchen in Folge ab.

### Steuerung

Gestartet und gestoppt wird **ausschließlich** über den Knopf *Cyclen starten* / *Stoppen* im Panel.
Die Mod belegt keine Tasten, die Offhand-Taste behält im Handelsfenster ihr Vanilla-Verhalten.

> **Wichtig:** Ohne das Plugin ist dieser Klick ein ganz normaler Offhand-Tausch — der Server würde
> die Offhand wirklich mit dem Inventarslot tauschen. Die Mod also nur auf Servern nutzen, die den
> Klick als Cycle-Anfrage auswerten.
>
> TradeCycle verweigert das Cyclen bei Villagern, mit denen bereits gehandelt wurde
> (`VILLAGER_LOCKED`), und bei Villagern ohne Beruf. Dann kommen keine neuen Angebote und der Lauf
> endet mit einer Zeitüberschreitung.

### Installation

1. **Server:** Sicherstellen, dass das Plugin **[TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** auf dem Server installiert ist.
2. **Client:** [Fabric Loader](https://fabricmc.net/use/) `0.20.1+` für Minecraft `26.2`, `26.3`, `26.4` oder `26.4.1` installieren.
3. [Fabric API](https://modrinth.com/mod/fabric-api) in den Ordner `mods/` legen (`0.161.0+26.2`,
   `0.169.4+26.3`, `0.169.4+26.4` bzw. `0.170.0+26.4.1`).
4. Den passenden TradeRecycler-Jar aus den [Releases](https://github.com/XCraftTM/TradeRecycler/releases) in den Ordner `mods/` legen (`TradeRecycler-26.2-<version>.jar`,
   `TradeRecycler-26.3-<version>.jar`, `TradeRecycler-26.4-<version>.jar` bzw. `TradeRecycler-26.4.1-<version>.jar`).
5. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) für den Einstellungsbildschirm (`20.0.2` für
   26.2, `21.0.3` für 26.3, `22.0.0-rc.1` für 26.4, `22.0.0-rc.2` für 26.4.1).

TradeRecycler selbst wird nur **auf dem Client** installiert, setzt aber zwingend das Server-Plugin **[TradeCycle](https://modrinth.com/plugin/tradecycle/versions)** voraus.

### Konfiguration

Mit Mod Menu gibt es für alle Optionen einen Einstellungsbildschirm, gegliedert in *Panel*,
*Suche*, *Cyclen* und *Rückmeldung* (inklusive der Knöpfe *Panelposition zurücksetzen* und
*Verzauberungsliste leeren*). Ohne Mod Menu wird
`config/traderecycler.json` bearbeitet, die automatisch angelegt wird:

| Schlüssel | Standard | Bedeutung |
| --- | --- | --- |
| `panelEnabled` | `true` | Panel überhaupt anzeigen |
| `onlyWithBookTrades` | `true` | nur bei Händlern mit verzauberten Büchern anzeigen |
| `hideWhenTraded` | `true` | Panel bei bereits behandelten Villagern ausblenden |
| `multiEnchantmentMode` | `false` | nach mehreren Verzauberungen gleichzeitig suchen |
| `targets` | `[]` | Zielliste des Mehrfach-Modus (`id`, `level`, optional `minPrice` / `maxPrice`) |
| `enchantmentId` | `minecraft:mending` | gesuchte Verzauberung (Einzelmodus) |
| `level` | `1` | gesuchte Stufe (Einzelmodus) |
| `exactLevel` | `false` | `true` = genau diese Stufe, `false` = mindestens |
| `minPrice` / `maxPrice` | `1` / `64` | Smaragd-Preisspanne (Vorgabe für Einträge ohne eigene) |
| `requireEmeraldPrice` | `true` | Angebote ohne Smaragdpreis überspringen |
| `cycleDelayMs` | `0` | zusätzliche Pause zwischen Cycles; `0` = so schnell wie der Server antwortet |
| `responseTimeoutMs` | `1500` | nach dieser Zeit ohne Antwort erneut anfragen |
| `maxTimeouts` | `5` | Zeitüberschreitungen in Folge bis zum Abbruch |
| `maxCycles` | `0` | Abbruch nach so vielen Cycles (`0` = unbegrenzt) |
| `swapSlot` | `-1` | Inventarslot (0–35) für den Cycle-Klick; `-1` wählt einen leeren |
| `customPosition` | `false` | true, sobald das Panel verschoben wurde |
| `panelOffsetX` / `panelOffsetY` | `0` | verschobene Position, relativ zum Handelsfenster |
| `panelWidth` | `160` | Panelbreite in Pixeln (92–260) |
| `panelRows` | `6` | sichtbare Zeilen der Verzauberungsliste (3–14) |
| `soundOnMatch` / `chatOnMatch` | `true` | Rückmeldung bei Treffer |

Wenn der Server das Cyclen begrenzt, `cycleDelayMs` erhöhen (zum Beispiel `50`).

### Bauen

```bash
./gradlew build
```

Dabei laufen auch die Unit-Tests des Angebotsscanners. Die Jars liegen danach in
`versions/<version>/build/libs/`. Entwicklungsclient starten:

```bash
./gradlew :26.2:runClient   # bzw. :26.3:runClient / :26.4:runClient / :26.4.1:runClient
```

### Weitere Minecraft-Version ergänzen

1. Version in `settings.gradle.kts` eintragen (`versions("26.2", "26.3", "26.4")`).
2. `versions/26.4/gradle.properties` mit `minecraft_version`, `loader_version`,
   `fabric_api_version` und `java_version` anlegen.
3. Aktive Version über `stonecutter.active("...")` in `stonecutter.gradle.kts` bzw. den generierten
   Gradle-Task wechseln und versionsabhängigen Code mit Stonecutter-Kommentaren abgrenzen:

```java
//? if >=26.3 {
/*neuerAufruf();
*///?} else
alterAufruf();
```

### Projektaufbau

```
settings.gradle.kts      Stonecutter-Versionsbaum
stonecutter.gradle.kts   aktive Version (Controller)
build.gradle.kts         Buildskript für jede Version
versions/<version>/      Eigenschaften je Version (26.2, 26.3, 26.4, 26.4.1)
src/main/java/dev/traderecycler/
  TradeRecycler.java     Client-Einstiegspunkt, Event-Registrierung
  config/                JSON-Konfiguration + Mod-Menu-Einstellungen
  cycle/                 paketgetriebene Cycle-Schleife + Angebotsscan (durch Unit-Tests abgedeckt)
  gui/                   Panel, Verzauberungsliste, Farben
  mixin/                 Hook für Handelsangebote, Render-Durchgang, Zugriff aufs Containerfenster
```

Das Panel zeichnet sich in einem eigenen Render-Durchgang: Seine Widgets stehen in `children` des
Screens (für die Eingabe), aber nicht in `renderables`. Ein Mixin zeichnet sie direkt nach
`extractContents` und beginnt dafür mit `nextStratum()` eine neue Schicht. Ohne das lägen die Items
der Handelsslots über dem Panel, weil Items innerhalb einer Schicht nach den flächigen Elementen
gezeichnet werden. Tooltips bekommen danach ihre eigene Schicht und liegen deshalb weiterhin oben.

Hinweis: Seit Minecraft 26.x wird das Spiel deobfuskiert ausgeliefert, der Build braucht daher keine
Mappings.

## License

MIT — see [LICENSE](LICENSE).
