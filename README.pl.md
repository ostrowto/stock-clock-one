# Stock Clock One

<p>
  <a href="README.md">🇬🇧 English</a> &nbsp;|&nbsp;
  <a href="README.de.md">🇩🇪 Deutsch</a> &nbsp;|&nbsp;
  <strong>🇵🇱 Polski</strong>
</p>

**Podwójny, synchronizowany z NTP zegar giełdowy i całodobowy monitor notowań na żywo na Androida napisany w Kotlin, Jetpack Compose, Material 3 oraz lokalnym SQLite — fabrycznie wyposażony w Top 20 największych spółek NASDAQ pod względem kapitalizacji oraz kolejkę dzienną GPW (Warszawa).**

![Stock Clock One — Widok poziomy jako stały monitor biurkowy](docs/01-landscape-live-nasdaq.png)

---

## ✨ Główne funkcje

- **Atomowa synchronizacja czasu NTP (`NtpTimeProvider`)** — odpytuje `time.google.com`, `time.cloudflare.com` oraz `pool.ntp.org` (z fallbackiem po nagłówku `Date` przez HTTPS), zapewniając dokładne odliczanie sesji i zamknięć świec.
- **Podwójne zegary giełdowe i odliczanie sesji (`TimeAndSessionEngine`):**
  - Pokazuje **zegar domowy** (wykrywany automatycznie, np. `WARSAW (PL)` z indeksem `WIG20`) obok **zegara giełdy** aktywnego instrumentu (np. `NEW YORK (ET)` z indeksem `IXIC`).
  - Obsługa faz sesji dla USA (`23×5` regular/pre/after-hours/overnight), Xetra (`XETR`), Frankfurtu (`XFRA`), Warszawy (`GPW`), Tokio (`TSE`), Seulu (`KRX`), Rijadu (`TADAWUL`), kryptowalut (`24×7`) oraz walut (`24×5`).
- **Gotowa lista obserwowanych — Top 20 NASDAQ + GPW Warszawa (`45/99` zapisanych):**
  - **20/20 monitorowanych (`★`):** `AAPL`, `GOOGL`, `MSFT`, `NVDA`, `AMZN`, `SPCX`, `ANT`, `AVGO`, `META`, `TSLA`, `WMT`, `MU`, `AMD`, `SKHY`, `CSCO`, `ASML`, `PLTR`, `COST`, `PANW`, `INTC`.
  - **25 spółek i ETF-ów z GPW Warszawa (kolejka dzienna `24h`):** `PKN.WA`, `PKO.WA`, `PEO.WA`, `PZU.WA`, `DNP.WA`, `CDR.WA`, `KGH.WA`, `SPL.WA`, `ALE.WA`, `LPP.WA`, `KRU.WA`, `PGE.WA`, `KTY.WA`, `MBK.WA`, `OPL.WA`, `ALR.WA`, `CPS.WA`, `BDX.WA`, `TPE.WA`, `JSW.WA` oraz 5 funduszy Beta ETF WIG.
  - Limit: do **`99` zapisanych instrumentów** i **`20` aktywnie rotowanych/monitorowanych** (`StockClockLimits`).
- **Notowania na żywo, sentyment opcji i podwójne źródła danych (`StockDataEngine`):**
  - Bezkluczowe notowania **Yahoo Finance**, serie intraday, świece OHLC, globalna wyszukiwarka oraz łańcuchy opcji USA (`CALL`/`PUT` open interest i wskaźnik).
  - Natywne bezkluczowe API **Deutsche Börse** (`XETR` / `XFRA`) po numerze ISIN oraz sentyment warrantów **Onvista**.
- **Interaktywne wykresy liniowe i świecowe:**
  - Dotknięcie wykresu przełącza tryb **`LINE`** ↔ **`CANDLES`** z linią poprzedniego zamknięcia, maksimami/minimami i oznaczeniem sesji rozszerzonych.
  - Pasek postępu aktualnej świecy (`1m`, `5m`, `1H`, `1D`) z opcjonalnym sygnałem dźwiękowym syntezowanym przez `AudioTrack`.
- **Lokalna historia SQLite 365 dni (`StockHistoryDb`):**
  - Przechowuje do 365 dni dziennych danych (open / mid-session / close / low / high / wolumen) oraz `quote_cache` dla natychmiastowego startu.
  - Dedykowane okno historii z zakresami `7D`, `14D`, `30D`, `90D` oraz `1Y`.
- **Globalna wyszukiwarka i szybkie dodawanie (`AddInstrumentDialog`):**
  - Szukaj po tickerze, nazwie spółki lub ISIN na rynkach USA, Niemiec, Polski (`.WA`), Japonii (`.T`), Korei (`.KS`), Arabii Saudyjskiej (`.SR`), FX (`EURUSD=X`) oraz krypto (`BTC-USD`).
- **Stały podgląd Always-On (monitor biurkowy lub ścienny):**
  - Aplikacja utrzymuje ekran **stale włączony** (`FLAG_KEEP_SCREEN_ON`) w pełnoekranowym trybie immersyjnym (ukryte paski systemowe), dzięki czemu telefon na podstawce lub zapasowy smartfon może bez przerwy działać jako żywy podgląd rynku na biurku albo stoliku nocnym.
  - **Automatyczna karuzela co 10 sekund** płynnie przełącza się przez nawet `20` monitorowanych spółek (`SHOW`) i sama pauzuje (`⏸ HOLD`), gdy sprawdzasz wykres, włączysz świece albo otworzysz okno dialogowe.
  - Automatycznie dopasowuje układ między **poziomym (`2412×1084`)** i **pionowym (`1084×2412`)** dzięki `fullSensor`.

---

## 📦 Fabryczna lista Top 20 NASDAQ

| # | Ticker | Spółka | # | Ticker | Spółka |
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

*Dodatkowo 25 instrumentów Giełdy Papierów Wartościowych w Warszawie (`GPW` / `WIG20` / Beta ETF) w dziennej kolejce odświeżania co `24h`.*

---

## 📸 Zrzuty ekranu (prawdziwy telefon Android)

### Widok poziomy (`2412×1084` — stały podgląd biurkowy)

#### 1. Podwójny zegar giełdowy i notowania NASDAQ (`WMT` — wykres liniowy)
![Poziomy podwójny zegar giełdowy i notowania NASDAQ](docs/01-landscape-live-nasdaq.png)

#### 2. Widok poziomy z wykresem (przełączenie na świece)
![Poziomy wykres świecowy](docs/02-landscape-candles.png)

#### 3. Rozwinięta lista obserwowanych w poziomie (`45/99` zapisanych, `★ 20/20` aktywnych)
![Pozioma rozwinięta lista obserwowanych](docs/03-landscape-watchlist.png)

### Widok pionowy i okna dialogowe (`1084×2412`)

#### 4. Podwójny zegar giełdowy i notowania NASDAQ (wykres liniowy)
![Podwójny zegar giełdowy i notowania NASDAQ](docs/01-portrait-live-nasdaq.png)

#### 5. Widok intraday na żywo (przełączenie na świece)
![Widok wykresu intraday](docs/02-portrait-candles.png)

#### 6. Rozwinięta lista obserwowanych (`45/99` zapisanych, `★ 20/20` aktywnych)
![Rozwinięta lista obserwowanych](docs/03-portrait-watchlist.png)

#### 7. Okno 365-dniowej historii w lokalnym SQLite
![Okno historii SQLite](docs/04-history-dialog.png)

#### 8. Globalna wyszukiwarka instrumentów i szybkie dodawanie
![Okno wyszukiwarki instrumentów](docs/05-add-search-dialog.png)

---

## 📱 Testowany sprzęt i kompatybilność z Androidem

Przetestowane na **5 fizycznych telefonach z Androidem** w zakresie **Android 9 → Android 17** (`API 28` → `API 37`), **3 GB → 8 GB RAM**, **HD+ → FHD+** oraz na układach **Qualcomm / MediaTek / Exynos** (`minSdk 26`):

| Urządzenie | Kod modelu | Android / API | Wersja systemu / nakładka | SoC / ABI | RAM | Ekran | Zweryfikowane obszary |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Nothing Phone (2a)** | `A142` (`Pacman`) | **Android 17** (`API 37`) | Nothing OS `C5.0-261203-1127` (łatki `2026-11-01`) | MediaTek `MT6886` (`arm64-v8a`) | ~8 GB (`7.2 GiB`) | `1084×2412` (`420 dpi`) | Urządzenie referencyjne, zrzuty pion i poziom (`2412×1084`), live Top 20 NASDAQ |
| **Samsung Galaxy S20 FE 5G** | `SM-G781B` (`r8q`) | **Android 13** (`API 33`) | One UI `5.1` (`G781BXXSIHYJ1`, łatki `2025-10-01`) | Snapdragon 865 `SM8250` (`arm64-v8a`) | ~8 GB (`7.4 GiB`) | `1080×2400` (`480 dpi`) | Ciągły tryb podglądu i adaptacyjny obrót |
| **Samsung Galaxy A21s** | `SM-A217F` (`a21s`) | **Android 12** (`API 31`) | One UI (`A217FXXSCDXE2`, łatki `2024-05-01`) | Samsung `Exynos 850` (`arm64-v8a`) | ~3 GB (`2.6 GiB`) | `720×1600` (`280 dpi`) | Test czytelności przy mniejszym RAM i niższym DPI |
| **Xiaomi Redmi Note 8T** | `Redmi Note 8T` | **Android 11** (`API 30`) | **MIUI 12.5** (`V125`) | `arm64-v8a` | ~4 GB (`3.55 GiB`) | klasa FHD+ | Ręczna instalacja APK i działanie w tle pod MIUI |
| **ASUS ZenFone Max Pro M1** | `ASUS_X00TD` | **Android 9** (`API 28`) | Czysty Android (`WW_X00TD`) | Snapdragon `SDM636` (`arm64-v8a`) | ~4 GB (`3.66 GiB`) | `1080×2160` (`480 dpi`) | Zweryfikowany tryb `immersive sticky` (ukrycie paska 3 przycisków i paska statusu na API 28) |

---

## 📥 Pobranie i instalacja APK (Android 8.0+)

Gotowy plik APK (wersja `debug`) jest dołączony do najnowszego wydania na GitHubie:

👉 **[Pobierz `stockclockone-debug.apk` z zakładki Releases](https://github.com/ostrowto/stock-clock-one/releases/latest)**

### Instalacja na telefonie (bez komputera)
1. Otwórz [stronę Releases](https://github.com/ostrowto/stock-clock-one/releases/latest) w przeglądarce na telefonie i pobierz **`stockclockone-debug.apk`**.
2. Stuknij pobrany plik i zezwól na **„Instalowanie nieznanych aplikacji”** dla przeglądarki lub menedżera plików.
3. Potwierdź instalację. Jeśli **Google Play Protect** wyświetli ostrzeżenie (standard dla plików APK spoza Sklepu Play), wybierz **Więcej szczegółów → Zainstaluj mimo to**.
4. Uruchom **StockClockOne**, wybierz strefę domową (np. `WARSAW (PL)`), a notowania NASDAQ pobiorą się automatycznie.

### Instalacja przez ADB (opcjonalnie)
```bash
adb install -r stockclockone-debug.apk
```

---

## 🏗️ Architektura i technologie

- **Język:** Kotlin `2.2.10`
- **Warstwa UI:** Jetpack Compose (`composeBom 2026.02.01`) + Material 3
- **Baza lokalna:** `SQLiteOpenHelper` (`daily_history` + `quote_cache`) oraz `SharedPreferences`
- **Współbieżność:** Kotlin Coroutines `1.8.1` (`Dispatchers.IO` dla NTP, notowań, historii i dźwięku)
- **Sieć i JSON:** `HttpURLConnection` + `org.json.JSONObject` (bez ciężkich zewnętrznych bibliotek HTTP/JSON)
- **Zewnętrzne API (bez kluczy API):** Yahoo Finance (`query1`/`query2`), API Deutsche Börse (`api.live.deutsche-boerse.com`), Onvista (warranty)
- **System budowania:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`), AGP `9.5.3`
- **Wersje SDK:** `minSdk 26` (Android 8.0+) • `targetSdk 36` • `compileSdk 37` • `versionName "1.0.0"`

```mermaid
flowchart LR
    UI["Interfejs Jetpack Compose<br/>MainActivity + StockClockDialogs"] --> C["Podwójny zegar i wykresy<br/>Linia / Świece + Postęp"]
    NTP["NtpTimeProvider<br/>Google / Cloudflare / Pool NTP<br/>+ fallback HTTPS Date"] --> UI
    SES["ExchangeSessionEngine<br/>US / GPW / XETR / TSE / KRX / FX"] --> UI
    DATA["StockDataEngine<br/>Yahoo / Deutsche Boerse / Onvista"] <--> UI
    DB["StockHistoryDb (SQLite)<br/>365d daily_history + quote_cache"] <--> UI
    PREF["WatchlistPrefs<br/>Top 20 NASDAQ + GPW + Ustawienia"] <--> UI
```

---

## 📁 Struktura projektu

```text
stock-clock-one/
├── stockclockone/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/stockclockone/
│       │   ├── MainActivity.kt            # UI dwóch zegarów, wykresy liniowe/świecowe, lista, rotacja
│       │   ├── StockClockDialogs.kt       # Wybór zegara domowego, wyszukiwarka i historia 365 dni
│       │   ├── StockClockTheme.kt         # Paleta barw, typografia i motyw Compose
│       │   ├── StockDataEngine.kt         # Klienci Yahoo Finance, Deutsche Boerse i Onvista
│       │   ├── StockModels.kt             # Modele, Top 20 NASDAQ + GPW i formattery
│       │   ├── StockStorage.kt            # SharedPreferences + SQLiteOpenHelper (365d + cache)
│       │   └── TimeAndSessionEngine.kt    # NTP, harmonogramy sesji, odliczanie świec i AudioTrack
│       └── res/                           # Adaptacyjne ikony, motyw i teksty
├── docs/                                  # Zrzuty ekranu (poziom 2412×1084 + pion 1084×2412)
├── gradle/                                # Gradle Wrapper i libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
├── LICENSE                                # MIT
├── README.md                              # Dokumentacja po angielsku
├── README.de.md                           # Dokumentacja po niemiecku
└── README.pl.md                           # Dokumentacja po polsku
```

---

## 🚀 Budowanie ze źródeł

### Android Studio
1. Sklonuj repozytorium i otwórz główny katalog w **Android Studio**:
   ```bash
   git clone https://github.com/ostrowto/stock-clock-one.git
   ```
2. Poczekaj na zakończenie Gradle Sync i uruchom **`stockclockone`** na dowolnym urządzeniu z Androidem 8.0+.

### Wiersz poleceń (Gradle Wrapper)
```bash
git clone https://github.com/ostrowto/stock-clock-one.git
cd stock-clock-one
./gradlew :stockclockone:assembleDebug
# Lub bezpośrednia instalacja na podłączonym urządzeniu:
./gradlew :stockclockone:installDebug
```

> **Uwaga:** W systemie Windows użyj `gradlew.bat` zamiast `./gradlew`.

---

## Powiązane projekty

- [**atomic-clock5**](https://github.com/ostrowto/atomic-clock5) — minimalny zegar NTP offline (bez API pogodowego).
- [**atomic-clock6-weather**](https://github.com/ostrowto/atomic-clock6-weather) — zegar NTP z pogodą na żywo Open-Meteo i prognozą godzinową.

---

## Licencja

[MIT](LICENSE) © 2026 ostrowto
