package com.example.stockclockone

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class DataSourceType {
    DEUTSCHE_BOERSE,
    YAHOO
}

enum class SessionTone {
    OPEN,
    EXTENDED,
    OVERNIGHT,
    CLOSED
}

enum class ExchangeKind {
    US_23X5,
    DE_XETR,
    DE_XFRA,
    PL_GPW,
    EU_GENERAL,
    JP_TSE,
    KR_KRX,
    SA_TADAWUL,
    CRYPTO_24X7,
    FX_24X5
}

data class ExchangeProfile(
    val kind: ExchangeKind,
    val code: String,
    val displayName: String,
    val zoneId: String
)

data class ExchangeIndexQuote(
    val exchangeKey: String,
    val label: String,
    val symbol: String,
    val value: Double,
    val changePct: Double,
    val fetchedAtMillis: Long = 0L
)

data class WatchlistItem(
    val id: String,
    val symbol: String,
    val displayName: String,
    val exchangeLabel: String,
    val isin: String? = null,
    val mic: String? = null,
    val dataSource: DataSourceType = DataSourceType.YAHOO,
    val isMonitored: Boolean = false,
    val isDisplayed: Boolean = false
)

enum class HistoryRange(val label: String, val days: Long?) {
    D7("7D", 7L),
    D14("14D", 14L),
    D30("30D", 30L),
    D90("90D", 90L),
    Y1("1Y", 365L)
}

data class OptionsSnapshot(
    val itemId: String,
    val sourceLabel: String,     // "ONVISTA" / "YAHOO"
    val nearestExpiry: String,   // e.g. "2027-01-13"
    val callCountOrVol: Long,    // warrants count (DB/Onvista) or OI/volume (US Yahoo)
    val putCountOrVol: Long,
    val metricUnit: String,      // "CNT" / "OI" / "VOL"
    val dominantSide: String,    // "CALL" / "PUT" / "EVEN"
    val topCallStrike: Double? = null,
    val topPutStrike: Double? = null,
    val topCallLeverage: Double? = null,
    val topPutLeverage: Double? = null,
    val fetchedAtMillis: Long = 0L
) {
    val total: Long get() = callCountOrVol + putCountOrVol
    val callSharePct: Double get() = if (total > 0L) (callCountOrVol * 100.0) / total else 50.0
    val putCallRatio: Double get() = if (callCountOrVol > 0L) putCountOrVol.toDouble() / callCountOrVol else 0.0
}

data class InstrumentQuote(
    val id: String,
    val symbol: String,
    val name: String,
    val exchangeLabel: String,
    val currency: String,
    val currentPrice: Double,
    val prevClose: Double,
    val regularClose: Double = 0.0,
    val changeAbs: Double,
    val changePct: Double,
    val volume: Long,
    val turnoverValue: Double? = null,
    val dayLow: Double = 0.0,
    val dayHigh: Double = 0.0,
    val sessionTag: String = "",
    val isExtendedSession: Boolean = false,
    val source: DataSourceType = DataSourceType.YAHOO,
    val quoteTimestampMillis: Long = 0L,
    val fetchedAtMillis: Long = 0L,
    val isStaleDaily: Boolean = false,
    val week52Low: Double = 0.0,
    val week52High: Double = 0.0,
    val resolvedIsin: String? = null,
    val intradaySeries: List<Double> = emptyList(),
    val intradayPoints: List<IntradayPoint> = emptyList(),
    val dayWindowStartSec: Long = 0L,
    val dayWindowEndSec: Long = 0L,
    val regularStartSec: Long = 0L,
    val regularEndSec: Long = 0L
)

data class IntradayPoint(
    val epochSec: Long,
    val price: Double,
    val volume: Long = 0L
)

data class IntradayData(
    val points: List<IntradayPoint> = emptyList(),
    val windowStartSec: Long = 0L,
    val windowEndSec: Long = 0L,
    val regularStartSec: Long = 0L,
    val regularEndSec: Long = 0L
)

data class DailyHistoryPoint(
    val itemId: String,
    val tradeDate: String, // yyyy-MM-dd
    val openPrice: Double,
    val midPrice: Double?, // nullable if historical intraday unavailable (> ~60 days)
    val closePrice: Double,
    val lowPrice: Double,
    val highPrice: Double,
    val volume: Long,
    val source: String
)

enum class SessionTransitionKind {
    START,
    CLOSE
}

data class SessionStatus(
    val phaseLabel: String,
    val detailText: String,
    val countdownText: String,
    val tone: SessionTone,
    val isTradingActive: Boolean,
    val transitionKind: SessionTransitionKind? = null,
    val transitionSecondsLeft: Int = 0
)

enum class ChartMode {
    LINE,
    CANDLES
}

data class OhlcCandle(
    val epochSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long = 0L
)

enum class CandleTimeframe(val label: String, val minutes: Int) {
    M1("1m", 1),
    M5("5m", 5),
    H1("1H", 60),
    D1("1D", 1440)
}

data class CandleProgress(
    val timeframe: CandleTimeframe,
    val elapsedSeconds: Long,
    val totalSeconds: Long,
    val remainingSeconds: Long,
    val progressFraction: Float,
    val windowStartText: String,
    val windowEndText: String,
    val isSessionActive: Boolean,
    val anchorDescription: String,
    val remainingCandles: Int = 0,
    val totalCandles: Int = 0,
    val isPreviewMode: Boolean = false,
    val sessionPhaseTag: String = "",
    val candleKey: Long = 0L
)

data class HomeClockPreset(
    val zoneId: String,
    val label: String,
    val defaultExchangeTag: String
)

object HomeClockPresets {
    val all: List<HomeClockPreset> = listOf(
        HomeClockPreset("Europe/Warsaw", "WARSAW (PL)", "GPW"),
        HomeClockPreset("Europe/Berlin", "FRANKFURT (DE)", "XETR"),
        HomeClockPreset("Europe/London", "LONDON (UK)", "LSE"),
        HomeClockPreset("Europe/Paris", "PARIS (FR)", "EPA"),
        HomeClockPreset("Europe/Zurich", "ZURICH (CH)", "SIX"),
        HomeClockPreset("Europe/Stockholm", "STOCKHOLM (SE)", "STO"),
        HomeClockPreset("America/New_York", "NEW YORK (ET)", "US"),
        HomeClockPreset("America/Chicago", "CHICAGO (CT)", "US"),
        HomeClockPreset("America/Los_Angeles", "LOS ANGELES (PT)", "US"),
        HomeClockPreset("America/Toronto", "TORONTO (CA)", "US"),
        HomeClockPreset("America/Sao_Paulo", "SAO PAULO (BR)", "US"),
        HomeClockPreset("Asia/Tokyo", "TOKYO (JST)", "TSE"),
        HomeClockPreset("Asia/Seoul", "SEOUL (KST)", "KRX"),
        HomeClockPreset("Asia/Riyadh", "RIYADH (AST)", "TADAWUL"),
        HomeClockPreset("Asia/Dubai", "DUBAI (GST)", "TADAWUL"),
        HomeClockPreset("Asia/Hong_Kong", "HONG KONG (HKT)", "TSE"),
        HomeClockPreset("Asia/Singapore", "SINGAPORE (SGT)", "TSE"),
        HomeClockPreset("Australia/Sydney", "SYDNEY (AET)", "TSE"),
        HomeClockPreset("UTC", "UTC", "US")
    )

    fun detectFromDevice(deviceZoneId: String = java.util.TimeZone.getDefault().id): HomeClockPreset {
        all.firstOrNull { it.zoneId.equals(deviceZoneId, ignoreCase = true) }?.let { return it }
        val city = deviceZoneId.substringAfterLast('/').replace('_', ' ').uppercase(java.util.Locale.US)
            .ifBlank { "LOCAL" }
        val defaultEx = when {
            deviceZoneId.startsWith("America/") -> "US"
            deviceZoneId.startsWith("Europe/Warsaw") -> "GPW"
            deviceZoneId.startsWith("Europe/") -> "XETR"
            deviceZoneId.startsWith("Asia/Tokyo") -> "TSE"
            deviceZoneId.startsWith("Asia/Seoul") -> "KRX"
            deviceZoneId.startsWith("Asia/Riyadh") -> "TADAWUL"
            else -> "US"
        }
        return HomeClockPreset(deviceZoneId, city, defaultEx)
    }
}

data class NtpStatus(
    val isSynced: Boolean = false,
    val offsetMillis: Long = 0L,
    val roundTripMillis: Long = 0L,
    val server: String = "",
    val lastSyncMillis: Long = 0L
)

data class SearchSuggestion(
    val symbol: String,
    val name: String,
    val exchangeLabel: String,
    val quoteType: String,
    val isin: String? = null,
    val mic: String? = null,
    val dataSource: DataSourceType = DataSourceType.YAHOO
)

object StockClockLimits {
    const val MAX_SAVED_ITEMS = 99
    const val MAX_MONITORED_ITEMS = 20
    const val HISTORY_RETENTION_DAYS = 365
    const val ACTIVE_POLL_OPEN_MS = 10_000L
    const val ACTIVE_POLL_CLOSED_MS = 90_000L
    const val DAILY_SWEEP_INTERVAL_MS = 24L * 60L * 60L * 1000L
}

object DefaultWatchlist {
    fun initialItems(): List<WatchlistItem> = listOf(
        // --- Top 20 largest NASDAQ companies by market cap (★ 20/20 monitored) ---
        WatchlistItem("AAPL", "AAPL", "Apple Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("GOOGL", "GOOGL", "Alphabet Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("MSFT", "MSFT", "Microsoft Corporation", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("NVDA", "NVDA", "NVIDIA Corporation", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("AMZN", "AMZN", "Amazon.com, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("SPCX", "SPCX", "Space Exploration Technologies", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("ANT", "ANT", "Anthropic, PBC", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("AVGO", "AVGO", "Broadcom Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("META", "META", "Meta Platforms, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("TSLA", "TSLA", "Tesla, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("WMT", "WMT", "Walmart Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("MU", "MU", "Micron Technology, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("AMD", "AMD", "Advanced Micro Devices, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("SKHY", "SKHY", "SK hynix Inc. (ADR)", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("CSCO", "CSCO", "Cisco Systems, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("ASML", "ASML", "ASML Holding N.V.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("PLTR", "PLTR", "Palantir Technologies Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("COST", "COST", "Costco Wholesale Corporation", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("PANW", "PANW", "Palo Alto Networks, Inc.", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        WatchlistItem("INTC", "INTC", "Intel Corporation", "NASDAQ", dataSource = DataSourceType.YAHOO, isMonitored = true),
        // --- Warsaw Stock Exchange (GPW / WIG20 & Beta ETFs, daily 24h queue) ---
        WatchlistItem("PKN.WA", "PKN.WA", "ORLEN S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("PKO.WA", "PKO.WA", "PKO Bank Polski", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("PEO.WA", "PEO.WA", "Bank Pekao S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("PZU.WA", "PZU.WA", "PZU S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("DNP.WA", "DNP.WA", "Dino Polska S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("CDR.WA", "CDR.WA", "CD Projekt S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("KGH.WA", "KGH.WA", "KGHM Polska Miedź", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("SPL.WA", "SPL.WA", "Santander Bank Polska", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ALE.WA", "ALE.WA", "Allegro.eu S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("LPP.WA", "LPP.WA", "LPP S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("KRU.WA", "KRU.WA", "KRUK S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("PGE.WA", "PGE.WA", "PGE S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("KTY.WA", "KTY.WA", "Grupa Kęty S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("MBK.WA", "MBK.WA", "mBank S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("OPL.WA", "OPL.WA", "Orange Polska S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ALR.WA", "ALR.WA", "Alior Bank S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("CPS.WA", "CPS.WA", "Cyfrowy Polsat S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("BDX.WA", "BDX.WA", "Budimex S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("TPE.WA", "TPE.WA", "TAURON Polska Energia", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("JSW.WA", "JSW.WA", "JSW S.A.", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ETFBW20TR.WA", "ETFBW20TR.WA", "Beta ETF WIG20TR", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ETFBM40TR.WA", "ETFBM40TR.WA", "Beta ETF mWIG40TR", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ETFBS80TR.WA", "ETFBS80TR.WA", "Beta ETF sWIG80TR", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ETFW20ST.WA", "ETFW20ST.WA", "Beta ETF WIG20short", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false),
        WatchlistItem("ETFW20L.WA", "ETFW20L.WA", "Beta ETF WIG20lev", "GPW", dataSource = DataSourceType.YAHOO, isMonitored = false)
    ).map { it.copy(isDisplayed = it.isMonitored) }
}

object Formatters {
    private val englishSymbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ' '
        decimalSeparator = '.'
    }

    fun currencyPrefix(currency: String): String = when (currency.uppercase(Locale.US)) {
        "USD" -> "$"
        "EUR" -> "€"
        "PLN" -> "PLN"
        "GBP" -> "£"
        "JPY" -> "¥"
        "KRW" -> "₩"
        "SAR" -> "SAR"
        "CHF" -> "CHF"
        else -> currency.uppercase(Locale.US)
    }

    fun formatPrice(value: Double, currency: String = "USD"): String {
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
        val pattern = when {
            currency.equals("JPY", ignoreCase = true) || currency.equals("KRW", ignoreCase = true) -> "#,##0"
            value >= 1000.0 -> "#,##0.00"
            value < 2.0 -> "#,##0.0000"
            else -> "#,##0.00"
        }
        val formatted = DecimalFormat(pattern, englishSymbols).format(value)
        return "${currencyPrefix(currency)}\u00A0$formatted"
    }

    fun formatPriceCompact(value: Double, currency: String): String {
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
        val pattern = when {
            currency.equals("JPY", ignoreCase = true) || currency.equals("KRW", ignoreCase = true) -> "#,##0"
            value < 2.0 -> "#,##0.0000"
            else -> "#,##0.00"
        }
        return DecimalFormat(pattern, englishSymbols).format(value)
    }

    fun formatSignedChange(absVal: Double, pctVal: Double, currency: String): String {
        val sign = if (pctVal >= 0.0) "+" else "−"
        val pct = DecimalFormat("0.00", englishSymbols).format(abs(pctVal))
        val absStr = DecimalFormat(
            if (abs(absVal) > 0.0 && abs(absVal) < 0.05) "0.0000" else "#,##0.00",
            englishSymbols
        ).format(abs(absVal))
        val prefix = currencyPrefix(currency)
        return "$sign$pct%  ($sign$prefix\u00A0$absStr)"
    }

    fun formatSignedPct(pctVal: Double): String {
        val sign = if (pctVal >= 0.0) "+" else "−"
        return "$sign${DecimalFormat("0.00", englishSymbols).format(abs(pctVal))}%"
    }

    fun formatVolumeFull(volume: Long): String {
        if (volume <= 0L) return "—"
        return DecimalFormat("#,##0", englishSymbols).format(volume)
    }

    fun formatVolumeShort(volume: Long): String {
        if (volume <= 0L) return "—"
        val df = DecimalFormat("0.00", englishSymbols)
        return when {
            volume >= 1_000_000_000L -> "${df.format(volume / 1_000_000_000.0)}B"
            volume >= 1_000_000L -> "${df.format(volume / 1_000_000.0)}M"
            volume >= 1_000L -> "${DecimalFormat("0.0", englishSymbols).format(volume / 1_000.0)}K"
            else -> volume.toString()
        }
    }

    /** Ultra-compact volume label designed to fit directly over individual chart bars/candles. */
    fun formatVolumeCompact(volume: Long): String {
        if (volume <= 0L) return ""
        val df1 = DecimalFormat("0.0", englishSymbols)
        return when {
            volume >= 1_000_000_000L -> "${df1.format(volume / 1_000_000_000.0)}B"
            volume >= 10_000_000L -> "${volume / 1_000_000L}M"
            volume >= 1_000_000L -> "${df1.format(volume / 1_000_000.0)}M"
            volume >= 10_000L -> "${volume / 1_000L}K"
            volume >= 1_000L -> "${df1.format(volume / 1_000.0)}K"
            else -> volume.toString()
        }
    }

    fun formatTurnover(value: Double?, currency: String): String? {
        if (value == null || value <= 0.0) return null
        val df = DecimalFormat("0.00", englishSymbols)
        val unit = currencyPrefix(currency)
        return when {
            value >= 1_000_000_000.0 -> "$unit\u00A0${df.format(value / 1_000_000_000.0)}B"
            value >= 1_000_000.0 -> "$unit\u00A0${df.format(value / 1_000_000.0)}M"
            value >= 1_000.0 -> "$unit\u00A0${DecimalFormat("0.0", englishSymbols).format(value / 1_000.0)}K"
            else -> "$unit\u00A0${DecimalFormat("#,##0", englishSymbols).format(value)}"
        }
    }

    fun formatIndexValue(value: Double): String {
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
        val pattern = if (value >= 10_000.0) "#,##0" else "#,##0.0"
        return DecimalFormat(pattern, englishSymbols).format(value)
    }
}
