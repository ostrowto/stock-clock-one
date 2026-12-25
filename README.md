# Stock Clock One

<p>
  <strong>🇬🇧 English</strong> &nbsp;|&nbsp;
  <a href="README.de.md">🇩🇪 Deutsch</a> &nbsp;|&nbsp;
  <a href="README.pl.md">🇵🇱 Polski</a>
</p>

**Dual-timezone, NTP-synchronized Android market clock and always-on live stock monitor built with Kotlin, Jetpack Compose, Material 3, and local SQLite — preloaded with the Top 20 largest NASDAQ companies by market cap plus a Warsaw Stock Exchange (GPW) background queue.**

![Stock Clock One — Always-On Landscape Desk Monitor](docs/01-landscape-live-nasdaq.png)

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
- **Always-On Desk & Wall Monitor (Continuous Live Display):**
  - Keeps the phone screen **permanently awake** (`FLAG_KEEP_SCREEN_ON`) in full-screen immersive mode (hidden system bars) so a docked or spare phone can stay running continuously as a live trading-desk or bedside market dashboard.
  - **Automatic 10-second ticker carousel** cycles smoothly through up to `20` monitored (`SHOW`) instruments and pauses automatically (`⏸ HOLD`) whenever you inspect a chart, switch to Candles, or open a dialog.
  - Adapts seamlessly between **landscape (`2412×1084`)** and **portrait (`1084×2412`)** orientations via `fullSensor`.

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

## 📸 Screenshots (Real Android Device)

### Landscape Mode (`2412×1084` — Always-On Desk View)

#### 1. Dual Market Clock & Live NASDAQ Quote (`WMT` — Line Chart)
![Landscape Dual Market Clock and Live NASDAQ Quote](docs/01-landscape-live-nasdaq.png)

#### 2. Landscape Live Chart (Candlestick Toggle)
![Landscape Candlestick Chart View](docs/02-landscape-candles.png)

#### 3. Landscape Expanded Watchlist (`45/99` Saved, `★ 20/20` Active)
![Landscape Expanded Watchlist](docs/03-landscape-watchlist.png)

### Portrait Mode & Dialogs (`1084×2412`)

#### 4. Dual Market Clock & Live NASDAQ Quote (Line Chart)
![Dual Market Clock and Live NASDAQ Quote](docs/01-portrait-live-nasdaq.png)

#### 5. Live Intraday View (Candlestick Toggle)
![Live Intraday Chart View](docs/02-portrait-candles.png)

#### 6. Expanded Watchlist (`45/99` Saved, `★ 20/20` Active)
![Expanded Watchlist Accordion](docs/03-portrait-watchlist.png)

#### 7. 365-Day Local SQLite History Dialog
![365-Day SQLite History Dialog](docs/04-history-dialog.png)

#### 8. Global Instrument Search & Quick Add Dialog
![Global Search and Quick Add Dialog](docs/05-add-search-dialog.png)

---

## 📱 Tested Hardware & Android Compatibility Matrix

Tested across **5 real physical Android devices** spanning **Android 9 → Android 17** (`API 28` → `API 37`), **3 GB → 8 GB RAM**, **HD+ → FHD+**, and **Qualcomm / MediaTek / Exynos** chipsets (`minSdk 26`):

| Device | Model Code | Android / API | OS Build / Skin | SoC / ABI | RAM | Display | Verified Highlights |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Nothing Phone (2a)** | `A142` (`Pacman`) | **Android 17** (`API 37`) | Nothing OS `C5.0-261203-1127` (Patch `2026-11-01`) | MediaTek `MT6886` (`arm64-v8a`) | ~8 GB (`7.2 GiB`) | `1084×2412` (`420 dpi`) | Primary reference, portrait & landscape screenshots (`2412×1084`), live Top 20 NASDAQ |
| **Samsung Galaxy S20 FE 5G** | `SM-G781B` (`r8q`) | **Android 13** (`API 33`) | One UI `5.1` (`G781BXXSIHYJ1`, Patch `2025-10-01`) | Snapdragon 865 `SM8250` (`arm64-v8a`) | ~8 GB (`7.4 GiB`) | `1080×2400` (`480 dpi`) | Continuous always-on display & adaptive rotation |
| **Samsung Galaxy A21s** | `SM-A217F` (`a21s`) | **Android 12** (`API 31`) | One UI (`A217FXXSCDXE2`, Patch `2024-05-01`) | Samsung `Exynos 850` (`arm64-v8a`) | ~3 GB (`2.6 GiB`) | `720×1600` (`280 dpi`) | Low-RAM & low-DPI readability check |
| **Xiaomi Redmi Note 8T** | `Redmi Note 8T` | **Android 11** (`API 30`) | **MIUI 12.5** (`V125`) | `arm64-v8a` | ~4 GB (`3.55 GiB`) | FHD+ class | Manual APK sideloading & MIUI background behavior |
| **ASUS ZenFone Max Pro M1** | `ASUS_X00TD` | **Android 9** (`API 28`) | Stock-like (`WW_X00TD`) | Snapdragon `SDM636` (`arm64-v8a`) | ~4 GB (`3.66 GiB`) | `1080×2160` (`480 dpi`) | Verified `immersive sticky` hiding of 3-button nav & status bars on legacy API 28 |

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
├── docs/                                  # Real-device screenshots (landscape 2412×1084 + portrait 1084×2412)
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
