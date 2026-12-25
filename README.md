# Stock Clock One

<p>
  <strong>🇬🇧 English</strong> &nbsp;|&nbsp;
  <a href="README.de.md">🇩🇪 Deutsch</a> &nbsp;|&nbsp;
  <a href="README.pl.md">🇵🇱 Polski</a>
</p>

**Dual-timezone, NTP-synchronized Android market clock and live stock monitor built with Kotlin, Jetpack Compose, Material 3, and local SQLite — preloaded with the Top 20 largest NASDAQ companies by market cap plus a Warsaw Stock Exchange (GPW) background queue.**

![Stock Clock One — Live Dual Clock & NASDAQ Quote](docs/01-portrait-live-nasdaq.png)

---

## ✨ Key Features

- **Atomic NTP Time Sync (`NtpTimeProvider`)** — queries `time.google.com`, `time.cloudflare.com`, and `pool.ntp.org` with an HTTPS `Date`-header fallback so exchange countdowns and candle boundaries stay accurate.
- **Dual Market Clocks & Session Countdowns (`TimeAndSessionEngine`):**
  - Displays your **Home clock** (default auto-detected from device, e.g., `WARSAW (PL)` with `WIG20`) side by side with the active instrument's **Exchange clock** (e.g., `NEW YORK (ET)` with `IXIC`).
  - Live session phase detection across US (`23×5` regular/pre/after-hours/overnight), Xetra (`XETR`), Frankfurt (`XFRA`), Warsaw (`GPW`), Tokyo (`TSE`), Seoul (`KRX`), Riyadh (`TADAWUL`), Crypto (`24×7`), and FX (`24×5`).
- **Preloaded Watchlist — Top 20 NASDAQ + Warsaw GPW (`45/99` saved):**
  - **20/20 monitored (`★`):** `AAPL`, `GOOGL`, `MSFT`, `NVDA`, `AMZN`, `SPCX`, `ANT`, `AVGO`, `META`, `TSLA`, `WMT`, `MU`, `AMD`, `SKHY`, `CSCO`, `ASML`, `PLTR`, `COST`, `PANW`, `INTC`.
  - **25 Warsaw GPW instruments (daily `24h` background queue):** `PKN.WA`, `PKO.WA`, `PEO.WA`, `PZU.WA`, `DNP.WA`, `CDR.WA`, `KGH.WA`, `SPL.WA`, `ALE.WA`, `LPP.WA`, `KRU.WA`, `PGE.WA`, `KTY.WA`, `MBK.WA`, `OPL.WA`, `ALR.WA`, `CPS.WA`, `BDX.WA`, `TPE.WA`, `JSW.WA`, and 5 Beta ETF WIG funds.
  - Supports up to **`99` saved instruments** and **`20` actively rotated/monitored** items (`StockClockLimits`).
- **Live Quotes, Options Sentiment & Dual Data Sources (`StockDataEngine`):**
  - Keyless **Yahoo Finance** quotes, intraday series, OHLC candles, global search, and US options chains (`CALL`/`PUT` open interest & ratio).
  - Native keyless **Deutsche Börse** JSON endpoint (`XETR` / `XFRA`) for direct ISIN lookups plus **Onvista** warrant sentiment support.
- **Interactive Line & Candlestick Charts:**
  - Tap the chart to switch between **`LINE`** and **`CANDLES`** views with previous-close reference line, high/low bounds, and extended-hours overlay.
  - Live **Candle Progress Bar** (`1m`, `5m`, `1H`, `1D`) with optional synthesized `AudioTrack` transition cues.
- **365-Day Local SQLite History (`StockHistoryDb`):**
  - Stores up to 365 days of daily open / mid-session / close / low / high / volume rows per ticker plus instant-startup `quote_cache`.
  - Dedicated History dialog with `7D`, `14D`, `30D`, `90D`, and `1Y` ranges.
- **Global Search & Quick Add (`AddInstrumentDialog`):**
  - Search by ticker, company name, or ISIN across US, Germany, Poland (`.WA`), Japan (`.T`), Korea (`.KS`), Saudi Arabia (`.SR`), FX (`EURUSD=X`), and Crypto (`BTC-USD`).
- **Portrait & Landscape Adaptive Layouts** — designed for both handheld checks and dedicated desk/bedside stands (`fullSensor`).

---

## 📦 Preloaded Top 20 NASDAQ Watchlist

| # | Ticker | Company | # | Ticker | Company |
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

*Plus 25 Warsaw Stock Exchange (`GPW` / `WIG20` / Beta ETF) instruments preloaded in the daily `24h` background refresh queue.*

---

## 📸 Screenshots (Real Android Device, 1084×2412)

### 1. Dual Market Clock & Live NASDAQ Quote (Line Chart)
![Dual Market Clock and Live NASDAQ Quote](docs/01-portrait-live-nasdaq.png)

### 2. Live Intraday View (Candlestick Toggle)
![Live Intraday Chart View](docs/02-portrait-candles.png)

### 3. Expanded Watchlist (`45/99` Saved, `★ 20/20` Active)
![Expanded Watchlist Accordion](docs/03-portrait-watchlist.png)

### 4. 365-Day Local SQLite History Dialog
![365-Day SQLite History Dialog](docs/04-history-dialog.png)

### 5. Global Instrument Search & Quick Add Dialog
![Global Search and Quick Add Dialog](docs/05-add-search-dialog.png)

---

## 📥 Download APK & Install (Android 8.0+)

A ready-to-install debug APK is attached to the latest GitHub Release:

👉 **[Download `stockclockone-debug.apk` from Releases](https://github.com/ostrowto/stock-clock-one/releases/latest)**

### Install on a Phone (No Computer Required)
1. Open the [Releases page](https://github.com/ostrowto/stock-clock-one/releases/latest) in your phone browser and download **`stockclockone-debug.apk`**.
2. Tap the downloaded file and allow **"Install unknown apps"** for your browser or file manager when prompted by Android.
3. Confirm installation. If **Google Play Protect** displays a warning (standard for APKs distributed outside Google Play), tap **More details → Install anyway**.
4. Open **StockClockOne**, pick your Home Clock preset (e.g., `WARSAW (PL)`), and live NASDAQ quotes will start loading automatically.

### Install via ADB (Optional)
```bash
adb install -r stockclockone-debug.apk
```

---

## 🏗️ Architecture & Tech Stack

- **Language:** Kotlin `2.2.10`
- **UI Framework:** Jetpack Compose (`composeBom 2026.02.01`) + Material 3
- **Persistence:** `SQLiteOpenHelper` (`daily_history` + `quote_cache`) & `SharedPreferences`
- **Concurrency:** Kotlin Coroutines `1.8.1` (`Dispatchers.IO` for NTP, market polling, history, and audio synthesis)
- **Networking & JSON:** `HttpURLConnection` + `org.json.JSONObject` (zero heavy third-party HTTP/JSON dependencies)
- **External APIs (Keyless):** Yahoo Finance (`query1`/`query2`), Deutsche Börse live price API (`api.live.deutsche-boerse.com`), Onvista warrants API
- **Build System:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`), AGP `9.5.3`
- **SDK Targets:** `minSdk 26` (Android 8.0+) • `targetSdk 36` • `compileSdk 37` • `versionName "1.0.0"`

```mermaid
flowchart LR
    UI["Jetpack Compose UI<br/>MainActivity + StockClockDialogs"] --> C["Dual Clock & Charts<br/>Line / Candles + Progress Bar"]
    NTP["NtpTimeProvider<br/>Google / Cloudflare / Pool NTP<br/>+ HTTPS Date Fallback"] --> UI
    SES["ExchangeSessionEngine<br/>US / GPW / XETR / TSE / KRX / FX"] --> UI
    DATA["StockDataEngine<br/>Yahoo / Deutsche Boerse / Onvista"] <--> UI
    DB["StockHistoryDb (SQLite)<br/>365d daily_history + quote_cache"] <--> UI
    PREF["WatchlistPrefs<br/>Top 20 NASDAQ + GPW + Settings"] <--> UI
```

---

## 📁 Project Structure

```text
stock-clock-one/
├── stockclockone/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/stockclockone/
│       │   ├── MainActivity.kt            # Dual-clock UI, line/candle charts, accordion, rotation loop
│       │   ├── StockClockDialogs.kt       # Home setup, global search/add & 365-day history dialogs
│       │   ├── StockClockTheme.kt         # Palette, typography & Compose theme
│       │   ├── StockDataEngine.kt         # Yahoo Finance, Deutsche Boerse & Onvista clients
│       │   ├── StockModels.kt             # Models, Top 20 NASDAQ + GPW DefaultWatchlist & formatters
│       │   ├── StockStorage.kt            # SharedPreferences + SQLiteOpenHelper (365d history + cache)
│       │   └── TimeAndSessionEngine.kt    # NTP sync, session schedules, candle countdown & AudioTrack cues
│       └── res/                           # Adaptive icons, theme & strings
├── docs/                                  # Real-device screenshots (1084×2412)
├── gradle/                                # Gradle wrapper & libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
├── LICENSE                                # MIT
├── README.md                              # English documentation
├── README.de.md                           # German documentation
└── README.pl.md                           # Polish documentation
```

---

## 🚀 Build from Source

### Android Studio
1. Clone and open the root folder in **Android Studio**:
   ```bash
   git clone https://github.com/ostrowto/stock-clock-one.git
   ```
2. Wait for Gradle Sync and run **`stockclockone`** on any Android 8.0+ device.

### Command Line (Gradle Wrapper)
```bash
git clone https://github.com/ostrowto/stock-clock-one.git
cd stock-clock-one
./gradlew :stockclockone:assembleDebug
# Or install directly onto a connected device:
./gradlew :stockclockone:installDebug
```

> **Note:** On Windows, use `gradlew.bat` instead of `./gradlew`.

---

## Related Projects

- [**atomic-clock5**](https://github.com/ostrowto/atomic-clock5) — minimal, offline-first NTP desk clock (no weather API).
- [**atomic-clock6-weather**](https://github.com/ostrowto/atomic-clock6-weather) — NTP desk clock with live Open-Meteo weather & hourly forecast.

---

## License

[MIT](LICENSE) © 2026 ostrowto
