# Stock Clock One

<p>
  <a href="README.md">🇬🇧 English</a> &nbsp;|&nbsp;
  <strong>🇩🇪 Deutsch</strong> &nbsp;|&nbsp;
  <a href="README.pl.md">🇵🇱 Polski</a>
</p>

**NTP-synchronisierte Dual-Zeitzonen-Börsenuhr und Always-On-Live-Aktienmonitor für Android mit Kotlin, Jetpack Compose, Material 3 und lokalem SQLite — vorbefüllt mit den Top 20 der größten NASDAQ-Unternehmen nach Marktkapitalisierung sowie einer Hintergrund-Warteschlange für die Warschauer Börse (GPW).**

![Stock Clock One — Always-On-Querformat-Tischmonitor](docs/01-landscape-live-nasdaq.png)

---

## ✨ Hauptfunktionen

- **Atomare NTP-Zeitsynchronisation (`NtpTimeProvider`)** — fragt `time.google.com`, `time.cloudflare.com` und `pool.ntp.org` ab (mit HTTPS-`Date`-Header-Fallback), sodass Börsen-Countdowns und Kerzenabschlüsse exakt bleiben.
- **Duale Marktuhren & Sitzungs-Countdowns (`TimeAndSessionEngine`):**
  - Zeigt die **Heimatuhr** (automatisch erkannt, z. B. `WARSAW (PL)` mit `WIG20`) direkt neben der **Börsenuhr** des aktiven Wertpapiers (z. B. `NEW YORK (ET)` mit `IXIC`).
  - Erkennung der Handelsphasen für US (`23×5` regulär/Pre/After-Hours/Overnight), Xetra (`XETR`), Frankfurt (`XFRA`), Warschau (`GPW`), Tokio (`TSE`), Seoul (`KRX`), Riad (`TADAWUL`), Krypto (`24×7`) und FX (`24×5`).
- **Vorbefüllte Watchlist — Top 20 NASDAQ + Warschau GPW (`45/99` gespeichert):**
  - **20/20 überwacht (`★`):** `AAPL`, `GOOGL`, `MSFT`, `NVDA`, `AMZN`, `SPCX`, `ANT`, `AVGO`, `META`, `TSLA`, `WMT`, `MU`, `AMD`, `SKHY`, `CSCO`, `ASML`, `PLTR`, `COST`, `PANW`, `INTC`.
  - **25 GPW-Werte aus Warschau (tägliche `24h`-Hintergrundwarteschlange):** `PKN.WA`, `PKO.WA`, `PEO.WA`, `PZU.WA`, `DNP.WA`, `CDR.WA`, `KGH.WA`, `SPL.WA`, `ALE.WA`, `LPP.WA`, `KRU.WA`, `PGE.WA`, `KTY.WA`, `MBK.WA`, `OPL.WA`, `ALR.WA`, `CPS.WA`, `BDX.WA`, `TPE.WA`, `JSW.WA` sowie 5 Beta-ETF-WIG-Fonds.
  - Unterstützt bis zu **`99` gespeicherte** und **`20` aktiv rotierende/überwachte** Titel (`StockClockLimits`).
- **Live-Kurse, Optionsstimmung & duale Datenquellen (`StockDataEngine`):**
  - Schlüssellose **Yahoo-Finance**-Kurse, Intraday-Reihen, OHLC-Kerzen, globale Suche und US-Optionsketten (`CALL`/`PUT` Open Interest & Quote).
  - Natives schlüsselloses **Deutsche-Börse**-JSON-API (`XETR` / `XFRA`) für direkte ISIN-Abfragen sowie **Onvista**-Optionsschein-Stimmung.
- **Interaktive Linien- und Kerzencharts:**
  - Tippen auf den Chart wechselt zwischen **`LINE`** und **`CANDLES`** inklusive Vortagesschluss-Linie, Hoch-/Tiefmarken und Extended-Hours-Anzeige.
  - Live-**Kerzen-Fortschrittsbalken** (`1m`, `5m`, `1H`, `1D`) mit optionalen synthetisierten `AudioTrack`-Signaltönen.
- **365-Tage-SQLite-Historie lokal (`StockHistoryDb`):**
  - Speichert bis zu 365 Tage tägliche Open-/Mid-Session-/Close-/Low-/High-/Volumen-Werte je Ticker sowie `quote_cache` für sofortigen Start.
  - Eigener Verlaufsdialog mit den Zeiträumen `7D`, `14D`, `30D`, `90D` und `1Y`.
- **Globale Suche & Schnellhinzufügen (`AddInstrumentDialog`):**
  - Suche nach Ticker, Firmenname oder ISIN weltweit (US, Deutschland, Polen `.WA`, Japan `.T`, Korea `.KS`, Saudi-Arabien `.SR`, FX `EURUSD=X`, Krypto `BTC-USD`).
- **Always-On-Tisch- & Wandmonitor (Daueranzeige auf dem Smartphone):**
  - Hält das Display **dauerhaft eingeschaltet** (`FLAG_KEEP_SCREEN_ON`) im immersiven Vollbildmodus (ausgeblendete Systemleisten), sodass ein angedocktes oder zweites Smartphone ständig als Live-Börsenmonitor auf dem Schreibtisch oder Nachttisch laufen kann.
  - **Automatisches 10-Sekunden-Karussell** wechselt flüssig durch bis zu `20` überwachte Titel (`SHOW`) und pausiert automatisch (`⏸ HOLD`), sobald man einen Chart antippt, auf Kerzen umschaltet oder ein Dialogfenster öffnet.
  - Passt sich nahtlos zwischen **Querformat (`2412×1084`)** und **Hochformat (`1084×2412`)** via `fullSensor` an.

---

## 📦 Vorbefüllte Top-20-NASDAQ-Watchlist

| # | Ticker | Unternehmen | # | Ticker | Unternehmen |
|---:|:---|:---|---:|:---|:---|
| 1 | `AAPL` | Apple Inc. | 11 | `WMT` | Walmart Inc. |
| 2 | `GOOGL` | Alphabet Inc. | 12 | `MU` | Micron Technology, Inc. |
| 3 | `MSFT` | Microsoft Corporation | 13 | `AMD` | Advanced Micro Devices, Inc. |
| 4 | `NVDA` | NVIDIA Corporation | 14 | `SKHY` | SK hynix Inc. (ADR) |
| 5 | `AMZN` | Amazon.com, Inc. | 15 | `CSCO` | Cisco Systems, Inc. |
| 6 | `SPCX` | Space Exploration Technologies | 16 | `ASML` | ASML Holding N.V. |
| 7 | `ANT` | Anthropic, PBC | 17 | `PLTR` | Palantir Technologies Inc. |
| 8 | `AVGO` | Broadcom Inc. | 18 | `COST` | Costco Wholesale Corporation |
| 9 | `META` | Meta Platforms, Inc. | 19 | `PANW` | Palo Alto Networks, Inc. |
| 10 | `TSLA` | Tesla, Inc. | 20 | `INTC` | Intel Corporation |

*Zusätzlich sind 25 Werte der Warschauer Börse (`GPW` / `WIG20` / Beta ETF) in der täglichen `24h`-Hintergrundwarteschlange enthalten.*

---

## 📸 Screenshots (Echtes Android-Gerät)

### Querformat (`2412×1084` — Always-On-Tischansicht)

#### 1. Duale Marktuhr & Live-NASDAQ-Kurs (`WMT` — Linienchart)
![Querformat Duale Marktuhr und Live-NASDAQ-Kurs](docs/01-landscape-live-nasdaq.png)

#### 2. Live-Chart im Querformat (Kerzen-Umschaltung)
![Querformat Kerzenchart-Ansicht](docs/02-landscape-candles.png)

#### 3. Erweiterte Watchlist im Querformat (`45/99` gespeichert, `★ 20/20` aktiv)
![Querformat Erweiterte Watchlist](docs/03-landscape-watchlist.png)

### Hochformat & Dialoge (`1084×2412`)

#### 4. Duale Marktuhr & Live-NASDAQ-Kurs (Linienchart)
![Duale Marktuhr und Live-NASDAQ-Kurs](docs/01-portrait-live-nasdaq.png)

#### 5. Live-Intraday-Ansicht (Kerzen-Umschaltung)
![Live-Intraday-Chartansicht](docs/02-portrait-candles.png)

#### 6. Erweiterte Watchlist (`45/99` gespeichert, `★ 20/20` aktiv)
![Erweiterte Watchlist](docs/03-portrait-watchlist.png)

#### 7. 365-Tage-SQLite-Verlaufsdialog
![365-Tage-SQLite-Verlaufsdialog](docs/04-history-dialog.png)

#### 8. Globale Suche & Hinzufügen-Dialog
![Globale Suche und Hinzufügen-Dialog](docs/05-add-search-dialog.png)

---

## 📱 Getestete Hardware & Android-Kompatibilitätsmatrix

Getestet auf **5 echten physischen Android-Geräten** von **Android 9 → Android 17** (`API 28` → `API 37`), **3 GB → 8 GB RAM**, **HD+ → FHD+** sowie **Qualcomm / MediaTek / Exynos**-Plattformen (`minSdk 26`):

| Gerät | Modellcode | Android / API | OS-Build / Oberfläche | SoC / ABI | RAM | Display | Getestete Schwerpunkte |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Nothing Phone (2a)** | `A142` (`Pacman`) | **Android 17** (`API 37`) | Nothing OS `C5.0-261203-1127` (Patch `2026-11-01`) | MediaTek `MT6886` (`arm64-v8a`) | ~8 GB (`7.2 GiB`) | `1084×2412` (`420 dpi`) | Referenzgerät, Hoch- & Querformat-Screenshots (`2412×1084`), Live-Top-20-NASDAQ |
| **Samsung Galaxy S20 FE 5G** | `SM-G781B` (`r8q`) | **Android 13** (`API 33`) | One UI `5.1` (`G781BXXSIHYJ1`, Patch `2025-10-01`) | Snapdragon 865 `SM8250` (`arm64-v8a`) | ~8 GB (`7.4 GiB`) | `1080×2400` (`480 dpi`) | Dauerbetrieb (Always-On) & adaptive Rotation |
| **Samsung Galaxy A21s** | `SM-A217F` (`a21s`) | **Android 12** (`API 31`) | One UI (`A217FXXSCDXE2`, Patch `2024-05-01`) | Samsung `Exynos 850` (`arm64-v8a`) | ~3 GB (`2.6 GiB`) | `720×1600` (`280 dpi`) | Lesbarkeit bei wenig RAM & niedriger DPI |
| **Xiaomi Redmi Note 8T** | `Redmi Note 8T` | **Android 11** (`API 30`) | **MIUI 12.5** (`V125`) | `arm64-v8a` | ~4 GB (`3.55 GiB`) | FHD+-Klasse | Manuelles APK-Sideloading & MIUI-Hintergrundverhalten |
| **ASUS ZenFone Max Pro M1** | `ASUS_X00TD` | **Android 9** (`API 28`) | Stock-nah (`WW_X00TD`) | Snapdragon `SDM636` (`arm64-v8a`) | ~4 GB (`3.66 GiB`) | `1080×2160` (`480 dpi`) | `Immersive sticky`: Ausblenden der 3-Tasten- & Statusleiste unter API 28 |

---

## 📥 APK herunterladen & installieren (ab Android 8.0+)

Ein installationsfertiges Debug-APK ist im neuesten GitHub-Release hinterlegt:

👉 **[`stockclockone-debug.apk` unter Releases herunterladen](https://github.com/ostrowto/stock-clock-one/releases/latest)**

### Installation auf dem Smartphone (ohne PC)
1. Öffne die [Releases-Seite](https://github.com/ostrowto/stock-clock-one/releases/latest) im Browser deines Smartphones und lade **`stockclockone-debug.apk`** herunter.
2. Tippe auf die heruntergeladene Datei und erlaube bei Nachfrage **„Unbekannte Apps installieren“** für deinen Browser oder Dateimanager.
3. Bestätige die Installation. Falls **Google Play Protect** eine Warnung anzeigt (üblich bei APKs außerhalb des Play Store), tippe auf **Weitere Details → Trotzdem installieren**.
4. Starte **StockClockOne**, wähle deine Heimatuhr (z. B. `WARSAW (PL)`), und die Live-NASDAQ-Kurse werden automatisch geladen.

### Installation über ADB (optional)
```bash
adb install -r stockclockone-debug.apk
```

---

## 🏗️ Architektur & Technologie-Stack

- **Sprache:** Kotlin `2.2.10`
- **UI-Framework:** Jetpack Compose (`composeBom 2026.02.01`) + Material 3
- **Persistenz:** `SQLiteOpenHelper` (`daily_history` + `quote_cache`) & `SharedPreferences`
- **Nebenläufigkeit:** Kotlin Coroutines `1.8.1` (`Dispatchers.IO` für NTP, Kursabfragen, Verlauf und Klangsynthese)
- **Netzwerk & JSON:** `HttpURLConnection` + `org.json.JSONObject` (keine schweren externen HTTP-/JSON-Bibliotheken)
- **Externe APIs (ohne API-Schlüssel):** Yahoo Finance (`query1`/`query2`), Deutsche-Börse-API (`api.live.deutsche-boerse.com`), Onvista-Optionsscheine
- **Build-System:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`), AGP `9.5.3`
- **SDK-Ziele:** `minSdk 26` (Android 8.0+) • `targetSdk 36` • `compileSdk 37` • `versionName "1.0.0"`

```mermaid
flowchart LR
    UI["Jetpack Compose UI<br/>MainActivity + StockClockDialogs"] --> C["Dual-Uhr & Charts<br/>Linie / Kerzen + Fortschritt"]
    NTP["NtpTimeProvider<br/>Google / Cloudflare / Pool NTP<br/>+ HTTPS-Date-Fallback"] --> UI
    SES["ExchangeSessionEngine<br/>US / GPW / XETR / TSE / KRX / FX"] --> UI
    DATA["StockDataEngine<br/>Yahoo / Deutsche Boerse / Onvista"] <--> UI
    DB["StockHistoryDb (SQLite)<br/>365d daily_history + quote_cache"] <--> UI
    PREF["WatchlistPrefs<br/>Top 20 NASDAQ + GPW + Einstellungen"] <--> UI
```

---

## 📁 Projektstruktur

```text
stock-clock-one/
├── stockclockone/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/stockclockone/
│       │   ├── MainActivity.kt            # Dual-Uhr-UI, Linien-/Kerzencharts, Akkordeon, Rotation
│       │   ├── StockClockDialogs.kt       # Heimatuhr-Setup, globale Suche & 365-Tage-Verlauf
│       │   ├── StockClockTheme.kt         # Farbpalette, Typografie & Compose-Theme
│       │   ├── StockDataEngine.kt         # Yahoo Finance, Deutsche Boerse & Onvista-Clients
│       │   ├── StockModels.kt             # Modelle, Top 20 NASDAQ + GPW Watchlist & Formatierer
│       │   ├── StockStorage.kt            # SharedPreferences + SQLiteOpenHelper (365d + Cache)
│       │   └── TimeAndSessionEngine.kt    # NTP-Sync, Handelszeiten, Kerzen-Timer & AudioTrack
│       └── res/                           # Adaptive App-Icons, Theme & Strings
├── docs/                                  # Screenshots (Querformat 2412×1084 + Hochformat 1084×2412)
├── gradle/                                # Gradle-Wrapper & libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
├── LICENSE                                # MIT
├── README.md                              # Englische Dokumentation
├── README.de.md                           # Deutsche Dokumentation
└── README.pl.md                           # Polnische Dokumentation
```

---

## 🚀 Aus dem Quellcode erstellen

### Android Studio
1. Repository klonen und Hauptordner in **Android Studio** öffnen:
   ```bash
   git clone https://github.com/ostrowto/stock-clock-one.git
   ```
2. Gradle Sync abwarten und **`stockclockone`** auf einem Gerät ab Android 8.0+ starten.

### Kommandozeile (Gradle Wrapper)
```bash
git clone https://github.com/ostrowto/stock-clock-one.git
cd stock-clock-one
./gradlew :stockclockone:assembleDebug
# Oder direkt auf einem verbundenen Gerät installieren:
./gradlew :stockclockone:installDebug
```

> **Hinweis:** Unter Windows `gradlew.bat` anstelle von `./gradlew` verwenden.

---

## Verwandte Projekte

- [**atomic-clock5**](https://github.com/ostrowto/atomic-clock5) — minimale Offline-NTP-Tischuhr (ohne Wetter-API).
- [**atomic-clock6-weather**](https://github.com/ostrowto/atomic-clock6-weather) — NTP-Tischuhr mit Open-Meteo Live-Wetter & Stundenvorhersage.

---

## Lizenz

[MIT](LICENSE) © 2026 ostrowto
