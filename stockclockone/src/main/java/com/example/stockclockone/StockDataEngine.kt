package com.example.stockclockone

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs

object StockDataEngine {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    private val intradayCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, IntradayData>>()
    private val ohlcCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<OhlcCandle>>>()
    private val optionsCache = java.util.concurrent.ConcurrentHashMap<String, OptionsSnapshot>()
    private val indexCache = java.util.concurrent.ConcurrentHashMap<String, ExchangeIndexQuote>()
    private val onvistaEntityCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private const val INTRADAY_CACHE_MS = 60_000L
    private const val OPTIONS_CACHE_MS = 15L * 60L * 1000L
    private const val INDEX_CACHE_OPEN_MS = 60_000L
    private const val INDEX_CACHE_CLOSED_MS = 15L * 60L * 1000L
    private const val CRUMB_CACHE_MS = 30L * 60L * 1000L

    @Volatile private var yahooCookie: String? = null
    @Volatile private var yahooCrumb: String? = null
    @Volatile private var yahooSessionAtMs: Long = 0L

    private fun httpGet(
        urlString: String,
        timeoutMs: Int = 8000,
        cookie: String? = null,
        accept: String = "application/json"
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", accept)
                if (!cookie.isNullOrBlank()) {
                    setRequestProperty("Cookie", cookie)
                }
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun fetchQuote(item: WatchlistItem, nowMillis: Long): InstrumentQuote? = withContext(Dispatchers.IO) {
        if (item.dataSource == DataSourceType.DEUTSCHE_BOERSE && !item.isin.isNullOrBlank() && !item.mic.isNullOrBlank()) {
            fetchDeutscheBoerseQuote(item, nowMillis)?.let { return@withContext it }
        }
        fetchYahooQuote(item, nowMillis)
    }

    /**
     * Native Deutsche Börse JSON endpoint (no API key required):
     * https://api.live.deutsche-boerse.com/v1/data/price_information/single?isin=...&mic=XETR|XFRA
     * Falls back to Yahoo Finance automatically if unavailable.
     */
    private fun fetchDeutscheBoerseQuote(item: WatchlistItem, nowMillis: Long): InstrumentQuote? {
        val isin = item.isin?.uppercase(Locale.US) ?: return null
        val mic = item.mic?.uppercase(Locale.US) ?: "XETR"
        val url = "https://api.live.deutsche-boerse.com/v1/data/price_information/single?isin=$isin&mic=$mic"
        val body = httpGet(url) ?: return null

        return runCatching {
            val j = JSONObject(body)
            val lastPrice = j.optDouble("lastPrice", 0.0)
            if (lastPrice <= 0.0 || lastPrice.isNaN()) return null

            val changeAbs = j.optDouble("changeToPrevDayAbsolute", 0.0)
            val changePct = j.optDouble("changeToPrevDayInPercent", 0.0)
            val closingPrevTradingDay = j.optDouble("closingPricePrevTradingDay", 0.0)

            // Deutsche Börse computes changeToPrevDay against the reference close prior to this trading day.
            // During extended Retail Early/Late sessions, closingPricePrevTradingDay can hold today's 17:30 regular close.
            val derivedPrevClose = if (abs(changeAbs) > 1e-6) {
                (lastPrice - changeAbs).takeIf { it > 0.0 } ?: closingPrevTradingDay
            } else {
                closingPrevTradingDay.takeIf { it > 0.0 } ?: lastPrice
            }

            val indicator = j.optString("lastPriceIndicator", "").takeIf { it != "null" }.orEmpty()
            val isRetailExtended = indicator.equals("R", ignoreCase = true)
            val sessionTag = when {
                isRetailExtended -> "RETAIL EARLY/LATE"
                mic == "XFRA" -> "FRANKFURT"
                else -> "XETRA"
            }

            val volume = if (j.isNull("turnoverInPieces")) 0L else j.optDouble("turnoverInPieces", 0.0).toLong()
            val turnoverEur = if (j.isNull("turnoverInEur")) null else j.optDouble("turnoverInEur", 0.0).takeIf { it > 0.0 }
            val dayLow = j.optDouble("dayLow", 0.0)
            val dayHigh = j.optDouble("dayHigh", 0.0)
            val w52Low = j.optDouble("weeks52Low", 0.0)
            val w52High = j.optDouble("weeks52High", 0.0)

            val currency = j.optJSONObject("currency")?.optString("originalValue", "EUR") ?: "EUR"
            val tsIso = j.optString("timestampLastPrice", "")
            val tsMillis = runCatching { OffsetDateTime.parse(tsIso).toInstant().toEpochMilli() }.getOrDefault(nowMillis)

            val intraday = fetchCachedIntradayData(item.symbol, nowMillis, lastPrice, tsMillis / 1000L)
            InstrumentQuote(
                id = item.id,
                symbol = item.symbol,
                name = item.displayName,
                exchangeLabel = mic,
                currency = currency,
                currentPrice = lastPrice,
                prevClose = derivedPrevClose,
                regularClose = if (isRetailExtended && closingPrevTradingDay > 0.0) closingPrevTradingDay else lastPrice,
                changeAbs = changeAbs,
                changePct = changePct,
                volume = volume,
                turnoverValue = turnoverEur,
                dayLow = dayLow,
                dayHigh = dayHigh,
                sessionTag = sessionTag,
                isExtendedSession = isRetailExtended,
                source = DataSourceType.DEUTSCHE_BOERSE,
                quoteTimestampMillis = tsMillis,
                fetchedAtMillis = nowMillis,
                isStaleDaily = false,
                week52Low = w52Low,
                week52High = w52High,
                resolvedIsin = isin,
                intradaySeries = intraday.points.map { it.price },
                intradayPoints = intraday.points,
                dayWindowStartSec = intraday.windowStartSec,
                dayWindowEndSec = intraday.windowEndSec,
                regularStartSec = intraday.regularStartSec,
                regularEndSec = intraday.regularEndSec
            )
        }.getOrNull()
    }

    private fun fetchCachedIntradayData(
        symbol: String,
        nowMillis: Long,
        latestPrice: Double,
        latestEpochSec: Long
    ): IntradayData {
        val cached = intradayCache[symbol]
        val base = if (cached != null && (nowMillis - cached.first) < INTRADAY_CACHE_MS) {
            cached.second
        } else {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val body = httpGet("https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=5m&range=1d&includePrePost=true", timeoutMs = 6000)
            val parsed = if (body != null) {
                runCatching {
                    val res = JSONObject(body).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                    extractIntradayData(res)
                }.getOrDefault(IntradayData())
            } else {
                cached?.second ?: IntradayData()
            }
            if (parsed.points.isNotEmpty()) {
                intradayCache[symbol] = nowMillis to parsed
            }
            parsed
        }
        return appendLivePoint(base, latestPrice, latestEpochSec)
    }

    private fun appendLivePoint(base: IntradayData, latestPrice: Double, latestEpochSec: Long): IntradayData {
        if (base.points.isEmpty() || latestPrice <= 0.0) return base
        val last = base.points.last()
        val pts = base.points.toMutableList()
        var wStart = base.windowStartSec
        var wEnd = base.windowEndSec
        val safeTs = if (latestEpochSec > 0L) latestEpochSec else last.epochSec
        // Append only if within the same trading day window (<= 10h after last bar)
        if (safeTs > last.epochSec + 60L && safeTs - last.epochSec <= 10L * 3600L) {
            pts.add(IntradayPoint(safeTs, latestPrice, 0L))
            if (wEnd > 0L && safeTs > wEnd) wEnd = safeTs
            if (wStart > 0L && safeTs < wStart) wStart = safeTs
        } else {
            pts[pts.lastIndex] = IntradayPoint(last.epochSec, latestPrice, last.volume)
        }
        return base.copy(points = pts, windowStartSec = wStart, windowEndSec = wEnd)
    }

    private fun extractIntradayData(result: JSONObject?, maxPoints: Int = 220): IntradayData {
        if (result == null) return IntradayData()
        val meta = result.optJSONObject("meta")
        val periods = meta?.optJSONObject("currentTradingPeriod")
        val preStart = periods?.optJSONObject("pre")?.optLong("start", 0L) ?: 0L
        val regStart = periods?.optJSONObject("regular")?.optLong("start", 0L) ?: 0L
        val regEnd = periods?.optJSONObject("regular")?.optLong("end", 0L) ?: 0L
        val postEnd = periods?.optJSONObject("post")?.optLong("end", 0L) ?: 0L

        val timestamps = result.optJSONArray("timestamp")
        val quoteObj = result.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
        val closes = quoteObj?.optJSONArray("close")
        val volumes = quoteObj?.optJSONArray("volume")
        if (closes == null || closes.length() == 0) {
            return IntradayData(
                windowStartSec = if (preStart > 0L) preStart else regStart,
                windowEndSec = if (postEnd > 0L) postEnd else regEnd,
                regularStartSec = regStart,
                regularEndSec = regEnd
            )
        }

        val raw = ArrayList<IntradayPoint>(closes.length())
        for (i in 0 until closes.length()) {
            if (!closes.isNull(i)) {
                val p = closes.optDouble(i, 0.0)
                val ts = timestamps?.optLong(i, 0L) ?: 0L
                val v = if (volumes != null && !volumes.isNull(i)) volumes.optLong(i, 0L).coerceAtLeast(0L) else 0L
                if (p > 0.0 && !p.isNaN() && p.isFinite()) {
                    raw.add(IntradayPoint(ts, p, v))
                }
            }
        }
        val sampled = if (raw.size <= maxPoints) {
            raw
        } else {
            val step = raw.size.toDouble() / maxPoints.toDouble()
            List(maxPoints) { idx ->
                val startI = (idx * step).toInt().coerceIn(0, raw.lastIndex)
                val endI = (((idx + 1) * step).toInt() - 1).coerceIn(startI, raw.lastIndex)
                var bucketVol = 0L
                for (j in startI..endI) bucketVol += raw[j].volume
                val lastPt = raw[endI]
                IntradayPoint(lastPt.epochSec, lastPt.price, bucketVol)
            }
        }

        val firstTs = sampled.firstOrNull { it.epochSec > 0L }?.epochSec ?: 0L
        val lastTs = sampled.lastOrNull { it.epochSec > 0L }?.epochSec ?: 0L

        var winStart = when {
            preStart > 0L -> preStart
            regStart > 0L -> regStart
            else -> firstTs
        }
        var winEnd = when {
            postEnd > 0L -> postEnd
            regEnd > 0L -> regEnd
            else -> lastTs
        }
        if (firstTs > 0L && firstTs < winStart) winStart = firstTs
        if (lastTs > 0L && lastTs > winEnd) winEnd = lastTs

        return IntradayData(
            points = sampled,
            windowStartSec = winStart,
            windowEndSec = winEnd,
            regularStartSec = regStart,
            regularEndSec = regEnd
        )
    }

    private fun fetchYahooQuote(item: WatchlistItem, nowMillis: Long): InstrumentQuote? {
        val encoded = URLEncoder.encode(item.symbol, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=5m&range=1d&includePrePost=true"
        val body = httpGet(url) ?: return null

        return runCatching {
            val root = JSONObject(body)
            val result = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0) ?: return null
            val meta = result.getJSONObject("meta")

            val regPrice = meta.optDouble("regularMarketPrice", 0.0)
            val prevClose = meta.optDouble("chartPreviousClose", 0.0)
                .takeIf { it > 0.0 }
                ?: meta.optDouble("previousClose", 0.0)
            val regTimeSec = meta.optLong("regularMarketTime", 0L)
            val volume = meta.optLong("regularMarketVolume", 0L)
            val dayLow = meta.optDouble("regularMarketDayLow", 0.0)
            val dayHigh = meta.optDouble("regularMarketDayHigh", 0.0)
            val w52Low = meta.optDouble("fiftyTwoWeekLow", 0.0)
            val w52High = meta.optDouble("fiftyTwoWeekHigh", 0.0)
            val currency = meta.optString("currency", "USD").ifBlank { "USD" }
            val rawExchange = meta.optString("exchangeName", item.exchangeLabel)
            val exchangeLabel = if (item.exchangeLabel.isNotBlank() && item.dataSource == DataSourceType.DEUTSCHE_BOERSE) {
                item.exchangeLabel
            } else {
                mapYahooExchange(rawExchange, item.symbol)
            }
            val displayName = meta.optString("longName")
                .ifBlank { meta.optString("shortName") }
                .ifBlank { item.displayName }

            // Check if includePrePost returned a newer extended-hours trade
            var finalPrice = regPrice
            var finalTsMillis = regTimeSec * 1000L
            var isExtended = false
            var sessionTag = ""

            val profile = ExchangeSessionEngine.resolveProfile(item)
            val session = ExchangeSessionEngine.evaluateSession(profile, nowMillis)
            val regStartSec = meta.optJSONObject("currentTradingPeriod")
                ?.optJSONObject("regular")?.optLong("start", 0L) ?: 0L
            val regEndSec = meta.optJSONObject("currentTradingPeriod")
                ?.optJSONObject("regular")?.optLong("end", 0L) ?: 0L

            val timestamps = result.optJSONArray("timestamp")
            val closes = result.optJSONObject("indicators")
                ?.optJSONArray("quote")?.optJSONObject(0)?.optJSONArray("close")

            if (profile.kind == ExchangeKind.US_23X5 && timestamps != null && closes != null && timestamps.length() > 0) {
                for (i in timestamps.length() - 1 downTo 0) {
                    if (!closes.isNull(i)) {
                        val barTs = timestamps.optLong(i, 0L)
                        val barPrice = closes.optDouble(i, 0.0)
                        if (barPrice > 0.0 && barTs > regTimeSec + 60L && (barTs < regStartSec || barTs > regEndSec)) {
                            finalPrice = barPrice
                            finalTsMillis = barTs * 1000L
                            isExtended = true
                            sessionTag = when {
                                barTs < regStartSec -> "PRE-MARKET"
                                session.phaseLabel == "OVERNIGHT" -> "OVERNIGHT"
                                else -> "AFTER-HOURS"
                            }
                        }
                        break
                    }
                }
            }

            if (finalPrice <= 0.0 || finalPrice.isNaN()) return null

            val intradayRaw = extractIntradayData(result)
            val intraday = appendLivePoint(intradayRaw, finalPrice, finalTsMillis / 1000L)
            if (intraday.points.isNotEmpty()) {
                intradayCache[item.symbol] = nowMillis to intraday
            }

            val referenceClose = if (prevClose > 0.0) prevClose else finalPrice
            val changeAbs = finalPrice - referenceClose
            val changePct = if (referenceClose > 0.0) (changeAbs / referenceClose) * 100.0 else 0.0

            InstrumentQuote(
                id = item.id,
                symbol = item.symbol,
                name = displayName,
                exchangeLabel = exchangeLabel,
                currency = currency,
                currentPrice = finalPrice,
                prevClose = referenceClose,
                regularClose = regPrice,
                changeAbs = changeAbs,
                changePct = changePct,
                volume = volume,
                turnoverValue = null,
                dayLow = dayLow,
                dayHigh = dayHigh,
                sessionTag = sessionTag,
                isExtendedSession = isExtended,
                source = DataSourceType.YAHOO,
                quoteTimestampMillis = finalTsMillis,
                fetchedAtMillis = nowMillis,
                isStaleDaily = false,
                week52Low = w52Low,
                week52High = w52High,
                resolvedIsin = item.isin,
                intradaySeries = intraday.points.map { it.price },
                intradayPoints = intraday.points,
                dayWindowStartSec = intraday.windowStartSec,
                dayWindowEndSec = intraday.windowEndSec,
                regularStartSec = intraday.regularStartSec,
                regularEndSec = intraday.regularEndSec
            )
        }.getOrNull()
    }

    /**
     * Fetches up to 1 year (365d) of daily OHLCV history in 1 request,
     * plus up to 60 days of 1H bars in 1 request to derive true mid-session prices.
     */
    suspend fun fetchYearlyHistory(item: WatchlistItem): List<DailyHistoryPoint> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(item.symbol, "UTF-8")
        val profile = ExchangeSessionEngine.resolveProfile(item)
        val zone = ZoneId.of(profile.zoneId)

        // 1. Mid-session map from 60d/1h bars (Yahoo limit for intraday history)
        val midByDate = mutableMapOf<String, Double>()
        val hourlyBody = httpGet("https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1h&range=60d", timeoutMs = 10_000)
        if (hourlyBody != null) {
            runCatching {
                val res = JSONObject(hourlyBody).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                val tsArr = res?.optJSONArray("timestamp")
                val quoteObj = res?.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                val closeArr = quoteObj?.optJSONArray("close")
                if (tsArr != null && closeArr != null) {
                    val barsByDay = mutableMapOf<String, MutableList<Pair<Int, Double>>>()
                    for (i in 0 until tsArr.length()) {
                        if (closeArr.isNull(i)) continue
                        val price = closeArr.optDouble(i, 0.0)
                        if (price <= 0.0 || price.isNaN()) continue
                        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochSecond(tsArr.optLong(i)), zone)
                        val dayKey = zdt.toLocalDate().toString()
                        val mins = zdt.hour * 60 + zdt.minute
                        barsByDay.getOrPut(dayKey) { mutableListOf() }.add(mins to price)
                    }
                    val targetMidMins = midSessionMinuteOfDay(profile.kind)
                    for ((dayKey, bars) in barsByDay) {
                        val closest = bars.minByOrNull { abs(it.first - targetMidMins) }
                        if (closest != null) {
                            midByDate[dayKey] = closest.second
                        }
                    }
                }
            }
        }

        // 2. Full 1-year daily OHLCV
        val dailyBody = httpGet("https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=1y", timeoutMs = 10_000)
            ?: return@withContext emptyList()

        runCatching {
            val res = JSONObject(dailyBody).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                ?: return@withContext emptyList()
            val tsArr = res.optJSONArray("timestamp") ?: return@withContext emptyList()
            val q = res.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                ?: return@withContext emptyList()
            val openArr = q.optJSONArray("open")
            val highArr = q.optJSONArray("high")
            val lowArr = q.optJSONArray("low")
            val closeArr = q.optJSONArray("close")
            val volArr = q.optJSONArray("volume")

            val out = mutableListOf<DailyHistoryPoint>()
            val cutoff = LocalDate.now().minusDays(StockClockLimits.HISTORY_RETENTION_DAYS.toLong())
            for (i in 0 until tsArr.length()) {
                if (closeArr == null || closeArr.isNull(i)) continue
                val close = closeArr.optDouble(i, 0.0)
                if (close <= 0.0 || close.isNaN()) continue
                val open = if (openArr != null && !openArr.isNull(i)) openArr.optDouble(i, close) else close
                val high = if (highArr != null && !highArr.isNull(i)) highArr.optDouble(i, maxOf(open, close)) else maxOf(open, close)
                val low = if (lowArr != null && !lowArr.isNull(i)) lowArr.optDouble(i, minOf(open, close)) else minOf(open, close)
                val vol = if (volArr != null && !volArr.isNull(i)) volArr.optLong(i, 0L) else 0L
                val date = Instant.ofEpochSecond(tsArr.optLong(i)).atZone(zone).toLocalDate()
                if (date.isBefore(cutoff)) continue
                val dateStr = date.toString()
                out.add(
                    DailyHistoryPoint(
                        itemId = item.id,
                        tradeDate = dateStr,
                        openPrice = if (open > 0.0) open else close,
                        midPrice = midByDate[dateStr],
                        closePrice = close,
                        lowPrice = if (low > 0.0) low else minOf(open, close),
                        highPrice = if (high > 0.0) high else maxOf(open, close),
                        volume = vol,
                        source = "YAHOO"
                    )
                )
            }
            out
        }.getOrElse { emptyList() }
    }

    private fun midSessionMinuteOfDay(kind: ExchangeKind): Int = when (kind) {
        ExchangeKind.US_23X5 -> 12 * 60 + 45 // ~12:45 ET (midpoint of 09:30-16:00)
        ExchangeKind.DE_XETR, ExchangeKind.EU_GENERAL -> 13 * 60 + 15
        ExchangeKind.DE_XFRA -> 15 * 60
        ExchangeKind.PL_GPW -> 13 * 60
        ExchangeKind.JP_TSE -> 12 * 60 + 15
        ExchangeKind.KR_KRX -> 12 * 60 + 15
        ExchangeKind.SA_TADAWUL -> 12 * 60 + 30
        ExchangeKind.CRYPTO_24X7, ExchangeKind.FX_24X5 -> 12 * 60
    }

    fun isAroundMidSession(item: WatchlistItem, nowMillis: Long): Boolean {
        val profile = ExchangeSessionEngine.resolveProfile(item)
        val zone = ZoneId.of(profile.zoneId)
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val mins = zdt.hour * 60 + zdt.minute
        val target = midSessionMinuteOfDay(profile.kind)
        return abs(mins - target) <= 30
    }

    suspend fun searchInstruments(query: String): List<SearchSuggestion> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val suggestions = mutableListOf<SearchSuggestion>()

        // Detect direct ISIN input (e.g., DE0007164600) — offer native Deutsche Börse XETR + XFRA!
        val isinRegex = Regex("^[A-Z]{2}[A-Z0-9]{9}[0-9]$")
        val upper = trimmed.uppercase(Locale.US)
        if (isinRegex.matches(upper)) {
            suggestions.add(
                SearchSuggestion(
                    symbol = upper,
                    name = "Deutsche Börse Xetra ($upper)",
                    exchangeLabel = "XETR",
                    quoteType = "ISIN",
                    isin = upper,
                    mic = "XETR",
                    dataSource = DataSourceType.DEUTSCHE_BOERSE
                )
            )
            suggestions.add(
                SearchSuggestion(
                    symbol = upper,
                    name = "Börse Frankfurt ($upper)",
                    exchangeLabel = "XFRA",
                    quoteType = "ISIN",
                    isin = upper,
                    mic = "XFRA",
                    dataSource = DataSourceType.DEUTSCHE_BOERSE
                )
            )
        }

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://query2.finance.yahoo.com/v1/finance/search?q=$encoded&quotesCount=14&newsCount=0"
        val body = httpGet(url)
        if (body != null) {
            runCatching {
                val quotes = JSONObject(body).optJSONArray("quotes")
                if (quotes != null) {
                    for (i in 0 until quotes.length()) {
                        val q = quotes.getJSONObject(i)
                        val sym = q.optString("symbol", "")
                        if (sym.isBlank()) continue
                        val name = q.optString("longname").ifBlank { q.optString("shortname") }.ifBlank { sym }
                        val rawEx = q.optString("exchange", "")
                        val type = q.optString("quoteType", "EQUITY")
                        val exLabel = mapYahooExchange(rawEx, sym)
                        if (suggestions.none { it.symbol.equals(sym, ignoreCase = true) && it.exchangeLabel == exLabel }) {
                            suggestions.add(
                                SearchSuggestion(
                                    symbol = sym,
                                    name = name,
                                    exchangeLabel = exLabel,
                                    quoteType = type,
                                    dataSource = DataSourceType.YAHOO
                                )
                            )
                        }
                    }
                }
            }
        }
        suggestions
    }

    private fun mapYahooExchange(rawExchange: String, symbol: String): String {
        val sym = symbol.uppercase(Locale.US)
        val ex = rawExchange.uppercase(Locale.US)
        return when {
            sym.endsWith(".WA") || ex == "WSE" -> "GPW"
            sym.endsWith(".DE") || ex == "GER" -> "XETR"
            sym.endsWith(".F") || ex == "FRA" -> "XFRA"
            sym.endsWith(".T") || ex == "JPX" || ex == "TYO" -> "TSE"
            sym.endsWith(".KS") || sym.endsWith(".KQ") || ex == "KSC" || ex == "KOE" -> "KRX"
            sym.endsWith(".SR") || ex == "SAU" -> "TADAWUL"
            sym.endsWith("=X") || ex == "CCY" -> "FX"
            sym.endsWith("-USD") || sym.endsWith("-EUR") || ex == "CCC" -> "CRYPTO"
            ex in listOf("NMS", "NGM", "NCM", "NAS") -> "NASDAQ"
            ex in listOf("NYQ", "NYS", "ASE", "PCX") -> "NYSE"
            ex == "LSE" || sym.endsWith(".L") -> "LSE"
            ex == "PAR" || sym.endsWith(".PA") -> "EPA"
            ex == "AMS" || sym.endsWith(".AS") -> "AMS"
            ex == "EBS" || sym.endsWith(".SW") -> "SIX"
            ex == "MIL" || sym.endsWith(".MI") -> "MIL"
            ex == "MCE" || sym.endsWith(".MC") -> "BME"
            ex == "STO" || sym.endsWith(".ST") -> "STO"
            ex.isNotBlank() -> ex
            else -> "GLOBAL"
        }
    }

    /**
     * Fetches dominant Call / Put exposure for the nearest expiration:
     * - German / Deutsche Börse (XETR/XFRA/ISIN): Onvista real warrant (Hebel) JSON API
     * - US / global stocks: Yahoo Finance v7 options chain (with cookie + crumb handshake)
     * Cached 15 min per instrument. Returns null cleanly if unavailable (never fabricated).
     */
    suspend fun fetchOptionsSnapshot(
        item: WatchlistItem,
        nowMillis: Long,
        force: Boolean = false
    ): OptionsSnapshot? = withContext(Dispatchers.IO) {
        val cached = optionsCache[item.id]
        if (!force && cached != null && (nowMillis - cached.fetchedAtMillis) < OPTIONS_CACHE_MS) {
            return@withContext cached
        }

        val fresh = if (item.exchangeLabel in listOf("XETR", "XFRA") ||
            item.dataSource == DataSourceType.DEUTSCHE_BOERSE ||
            !item.isin.isNullOrBlank()
        ) {
            fetchOnvistaWarrants(item, nowMillis) ?: fetchYahooOptionsChain(item, nowMillis)
        } else {
            fetchYahooOptionsChain(item, nowMillis)
        }

        if (fresh != null) {
            optionsCache[item.id] = fresh
        }
        fresh ?: cached
    }

    private fun resolveOnvistaEntityValue(item: WatchlistItem): String? {
        val key = item.isin?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
            ?: item.symbol.substringBefore('.').uppercase(Locale.US)
        onvistaEntityCache[key]?.let { return it }

        val encoded = URLEncoder.encode(key, "UTF-8")
        val body = httpGet("https://api.onvista.de/api/v1/main/search?searchValue=$encoded", timeoutMs = 7000)
            ?: return null
        return runCatching {
            val list = JSONObject(body).optJSONObject("instrumentList")?.optJSONArray("list")
                ?: return null
            for (i in 0 until list.length()) {
                val entry = list.optJSONObject(i) ?: continue
                val et = entry.optString("entityType", "")
                val ev = entry.optString("entityValue", "")
                if (et.equals("STOCK", ignoreCase = true) && ev.isNotBlank()) {
                    onvistaEntityCache[key] = ev
                    return ev
                }
            }
            null
        }.getOrNull()
    }

    private fun fetchOnvistaWarrants(item: WatchlistItem, nowMillis: Long): OptionsSnapshot? {
        val entityVal = resolveOnvistaEntityValue(item) ?: return null
        val base = "https://api.onvista.de/api/v1/derivatives/finder/configuration_query" +
            "?application=WEBSITE&device=DESKTOP&entityTypeUnderlying=STOCK" +
            "&entityValueUnderlying=$entityVal&page=0&perPage=10&sort=dateMaturity&order=ASC"
        val callBody = httpGet("$base&queryParameters=entitySubType%3DWARRANT%26idExerciseRight%3D2%26", timeoutMs = 8000)
            ?: return null
        val putBody = httpGet("$base&queryParameters=entitySubType%3DWARRANT%26idExerciseRight%3D1%26", timeoutMs = 8000)
            ?: return null

        return runCatching {
            val cj = JSONObject(callBody)
            val pj = JSONObject(putBody)
            val callTotal = cj.optLong("total", 0L)
            val putTotal = pj.optLong("total", 0L)
            if (callTotal + putTotal <= 0L) return null

            val cPick = pickNearestActiveWarrant(cj.optJSONArray("list"))
            val pPick = pickNearestActiveWarrant(pj.optJSONArray("list"))

            val expiry = listOfNotNull(cPick?.first, pPick?.first)
                .filter { it.isNotBlank() }
                .minOrNull()
                .orEmpty()

            val dom = when {
                callTotal > putTotal -> "CALL"
                putTotal > callTotal -> "PUT"
                else -> "EVEN"
            }

            OptionsSnapshot(
                itemId = item.id,
                sourceLabel = "DB/ONV",
                nearestExpiry = expiry,
                callCountOrVol = callTotal,
                putCountOrVol = putTotal,
                metricUnit = "CNT",
                dominantSide = dom,
                topCallStrike = cPick?.second,
                topPutStrike = pPick?.second,
                topCallLeverage = cPick?.third,
                topPutLeverage = pPick?.third,
                fetchedAtMillis = nowMillis
            )
        }.getOrNull()
    }

    /** Returns Triple(maturityDate, strike, leverage) preferring the nearest entry with leverage > 0. */
    private fun pickNearestActiveWarrant(arr: org.json.JSONArray?): Triple<String, Double?, Double?>? {
        if (arr == null || arr.length() == 0) return null
        var fallback: Triple<String, Double?, Double?>? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val mat = o.optString("dateMaturity", "").take(10)
            val strike = o.optDouble("strikeAbs", 0.0).takeIf { it > 0.0 && !it.isNaN() }
            val lev = o.optDouble("leverage", 0.0).takeIf { it > 0.0 && !it.isNaN() && it.isFinite() }
            if (fallback == null && mat.isNotBlank()) {
                fallback = Triple(mat, strike, lev)
            }
            if (mat.isNotBlank() && lev != null) {
                return Triple(mat, strike, lev)
            }
        }
        return fallback
    }

    private fun ensureYahooOptionsSession(nowMillis: Long): Pair<String, String>? {
        val c = yahooCookie
        val cr = yahooCrumb
        if (!c.isNullOrBlank() && !cr.isNullOrBlank() && (nowMillis - yahooSessionAtMs) < CRUMB_CACHE_MS) {
            return c to cr
        }
        // Step 1: cookie from fc.yahoo.com (404 is expected)
        val cookieHeader = runCatching {
            val conn = (URL("https://fc.yahoo.com").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", UA)
            }
            conn.responseCode
            val setCookies = conn.headerFields["Set-Cookie"]
                ?: conn.headerFields["set-cookie"]
                ?: emptyList()
            conn.disconnect()
            setCookies.mapNotNull { it.substringBefore(';').trim().takeIf { p -> p.contains('=') } }
                .joinToString("; ")
        }.getOrNull().orEmpty()

        if (cookieHeader.isBlank()) return null

        // Step 2: crumb paired with that cookie
        val crumb = httpGet(
            "https://query1.finance.yahoo.com/v1/test/getcrumb",
            timeoutMs = 6000,
            cookie = cookieHeader,
            accept = "*/*"
        )
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.startsWith("{") }
            ?: return null

        yahooCookie = cookieHeader
        yahooCrumb = crumb
        yahooSessionAtMs = nowMillis
        return cookieHeader to crumb
    }

    private fun fetchYahooOptionsChain(item: WatchlistItem, nowMillis: Long): OptionsSnapshot? {
        if (item.exchangeLabel in listOf("CRYPTO", "FX")) return null
        val (cookie, crumb) = ensureYahooOptionsSession(nowMillis) ?: return null
        val encSym = URLEncoder.encode(item.symbol, "UTF-8")
        val encCrumb = URLEncoder.encode(crumb, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v7/finance/options/$encSym?crumb=$encCrumb"
        val body = httpGet(url, timeoutMs = 8000, cookie = cookie) ?: return null

        return runCatching {
            val res = JSONObject(body).optJSONObject("optionChain")?.optJSONArray("result")?.optJSONObject(0)
                ?: return null
            val expDates = res.optJSONArray("expirationDates")
            val optZero = res.optJSONArray("options")?.optJSONObject(0) ?: return null
            if (expDates == null || expDates.length() == 0) return null

            val expSec = expDates.optLong(0, 0L)
            val expiry = if (expSec > 0L) {
                Instant.ofEpochSecond(expSec).atZone(ZoneId.of("UTC")).toLocalDate().toString()
            } else ""

            val calls = optZero.optJSONArray("calls")
            val puts = optZero.optJSONArray("puts")

            var callOi = 0L
            var callVol = 0L
            var bestCallOi = -1L
            var bestCallStrike: Double? = null
            if (calls != null) {
                for (i in 0 until calls.length()) {
                    val c = calls.optJSONObject(i) ?: continue
                    val oi = c.optLong("openInterest", 0L)
                    val vol = c.optLong("volume", 0L)
                    callOi += oi
                    callVol += vol
                    val score = if (oi > 0L) oi else vol
                    if (score > bestCallOi) {
                        bestCallOi = score
                        bestCallStrike = c.optDouble("strike", 0.0).takeIf { it > 0.0 && !it.isNaN() }
                    }
                }
            }

            var putOi = 0L
            var putVol = 0L
            var bestPutOi = -1L
            var bestPutStrike: Double? = null
            if (puts != null) {
                for (i in 0 until puts.length()) {
                    val p = puts.optJSONObject(i) ?: continue
                    val oi = p.optLong("openInterest", 0L)
                    val vol = p.optLong("volume", 0L)
                    putOi += oi
                    putVol += vol
                    val score = if (oi > 0L) oi else vol
                    if (score > bestPutOi) {
                        bestPutOi = score
                        bestPutStrike = p.optDouble("strike", 0.0).takeIf { it > 0.0 && !it.isNaN() }
                    }
                }
            }

            val useOi = (callOi + putOi) > 0L
            val cMetric = if (useOi) callOi else callVol
            val pMetric = if (useOi) putOi else putVol
            if (cMetric + pMetric <= 0L) return null

            val dom = when {
                cMetric > pMetric -> "CALL"
                pMetric > cMetric -> "PUT"
                else -> "EVEN"
            }

            OptionsSnapshot(
                itemId = item.id,
                sourceLabel = "YAHOO",
                nearestExpiry = expiry,
                callCountOrVol = cMetric,
                putCountOrVol = pMetric,
                metricUnit = if (useOi) "OI" else "VOL",
                dominantSide = dom,
                topCallStrike = bestCallStrike,
                topPutStrike = bestPutStrike,
                fetchedAtMillis = nowMillis
            )
        }.getOrNull()
    }

    private data class ExchangeIndexSpec(val key: String, val label: String, val symbol: String)

    fun exchangeIndexKey(profile: ExchangeProfile): String? = resolveIndexSpec(profile)?.key

    private fun resolveIndexSpec(profile: ExchangeProfile): ExchangeIndexSpec? = when (profile.kind) {
        ExchangeKind.PL_GPW -> ExchangeIndexSpec("GPW", "WIG20", "WIG20.WA")
        ExchangeKind.DE_XETR, ExchangeKind.DE_XFRA -> ExchangeIndexSpec("DE", "DAX", "^GDAXI")
        ExchangeKind.US_23X5 -> when (profile.code.uppercase(Locale.US)) {
            "NASDAQ" -> ExchangeIndexSpec("US_IXIC", "IXIC", "^IXIC")
            "NYSE" -> ExchangeIndexSpec("US_GSPC", "S&P 500", "^GSPC")
            else -> ExchangeIndexSpec("US_GSPC", "S&P 500", "^GSPC")
        }
        ExchangeKind.EU_GENERAL -> when (profile.code.uppercase(Locale.US)) {
            "LSE" -> ExchangeIndexSpec("LSE", "FTSE", "^FTSE")
            "EPA" -> ExchangeIndexSpec("EPA", "CAC 40", "^FCHI")
            "AMS" -> ExchangeIndexSpec("AMS", "AEX", "^AEX")
            "SIX" -> ExchangeIndexSpec("SIX", "SMI", "^SSMI")
            "MIL" -> ExchangeIndexSpec("MIL", "MIB", "FTSEMIB.MI")
            "BME" -> ExchangeIndexSpec("BME", "IBEX", "^IBEX")
            "STO" -> ExchangeIndexSpec("STO", "OMXS30", "^OMX")
            else -> null
        }
        ExchangeKind.JP_TSE -> ExchangeIndexSpec("TSE", "NIKKEI", "^N225")
        ExchangeKind.KR_KRX -> ExchangeIndexSpec("KRX", "KOSPI", "^KS11")
        ExchangeKind.SA_TADAWUL -> ExchangeIndexSpec("TADAWUL", "TASI", "^TASI.SR")
        ExchangeKind.CRYPTO_24X7, ExchangeKind.FX_24X5 -> null
    }

    suspend fun fetchExchangeIndex(
        profile: ExchangeProfile,
        nowMillis: Long,
        isOpen: Boolean,
        force: Boolean = false
    ): ExchangeIndexQuote? = withContext(Dispatchers.IO) {
        val spec = resolveIndexSpec(profile) ?: return@withContext null
        val cached = indexCache[spec.key]
        val maxAge = if (isOpen) INDEX_CACHE_OPEN_MS else INDEX_CACHE_CLOSED_MS
        if (!force && cached != null && (nowMillis - cached.fetchedAtMillis) < maxAge) {
            return@withContext cached
        }

        val enc = URLEncoder.encode(spec.symbol, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$enc?interval=1d&range=2d"
        val body = httpGet(url, timeoutMs = 7000, accept = "*/*") ?: return@withContext cached

        val parsed = runCatching {
            val res = JSONObject(body).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                ?: return@runCatching null
            val meta = res.optJSONObject("meta") ?: return@runCatching null
            val price = meta.optDouble("regularMarketPrice", 0.0)
            if (price <= 0.0 || price.isNaN()) return@runCatching null

            val changePct = if (meta.has("regularMarketChangePercent") && !meta.isNull("regularMarketChangePercent")) {
                meta.optDouble("regularMarketChangePercent", 0.0)
            } else {
                val closes = res.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)?.optJSONArray("close")
                val validCloses = buildList {
                    if (closes != null) {
                        for (i in 0 until closes.length()) {
                            if (!closes.isNull(i)) {
                                val v = closes.optDouble(i, 0.0)
                                if (v > 0.0 && !v.isNaN()) add(v)
                            }
                        }
                    }
                }
                val prev = when {
                    validCloses.size >= 2 -> validCloses[validCloses.size - 2]
                    meta.has("previousClose") && !meta.isNull("previousClose") -> meta.optDouble("previousClose", 0.0)
                    else -> meta.optDouble("chartPreviousClose", 0.0)
                }
                if (prev > 0.0) ((price - prev) / prev) * 100.0 else 0.0
            }

            ExchangeIndexQuote(
                exchangeKey = spec.key,
                label = spec.label,
                symbol = spec.symbol,
                value = price,
                changePct = if (changePct.isNaN() || changePct.isInfinite()) 0.0 else changePct,
                fetchedAtMillis = nowMillis
            )
        }.getOrNull()

        if (parsed != null) {
            indexCache[spec.key] = parsed
            parsed
        } else {
            cached
        }
    }

    suspend fun fetchOhlcCandles(
        symbol: String,
        timeframe: CandleTimeframe,
        nowMillis: Long,
        maxCandles: Int = 10,
        force: Boolean = false
    ): List<OhlcCandle> = withContext(Dispatchers.IO) {
        val key = "${symbol.uppercase(Locale.US)}:${timeframe.name}"
        val cacheTtl = when (timeframe) {
            CandleTimeframe.M1 -> 15_000L
            CandleTimeframe.M5 -> 30_000L
            CandleTimeframe.H1 -> 120_000L
            CandleTimeframe.D1 -> 15L * 60L * 1000L
        }
        val cached = ohlcCache[key]
        if (!force && cached != null && (nowMillis - cached.first) < cacheTtl) {
            return@withContext cached.second.takeLast(maxCandles)
        }

        val (interval, range, includePrePost) = when (timeframe) {
            CandleTimeframe.M1 -> Triple("1m", "1d", true)
            CandleTimeframe.M5 -> Triple("5m", "2d", true)
            CandleTimeframe.H1 -> Triple("60m", "5d", true)
            CandleTimeframe.D1 -> Triple("1d", "1mo", false)
        }
        val enc = URLEncoder.encode(symbol, "UTF-8")
        val pp = if (includePrePost) "&includePrePost=true" else ""
        fun parseOhlc(jsonBody: String): List<OhlcCandle> = runCatching {
            val res = JSONObject(jsonBody).optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                ?: return@runCatching emptyList()
            val timestamps = res.optJSONArray("timestamp") ?: return@runCatching emptyList()
            val q = res.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                ?: return@runCatching emptyList()
            val opens = q.optJSONArray("open") ?: return@runCatching emptyList()
            val highs = q.optJSONArray("high") ?: return@runCatching emptyList()
            val lows = q.optJSONArray("low") ?: return@runCatching emptyList()
            val closes = q.optJSONArray("close") ?: return@runCatching emptyList()
            val volumes = q.optJSONArray("volume")

            val list = ArrayList<OhlcCandle>(timestamps.length())
            for (i in 0 until timestamps.length()) {
                if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
                val o = opens.optDouble(i, 0.0)
                val h = highs.optDouble(i, 0.0)
                val l = lows.optDouble(i, 0.0)
                val c = closes.optDouble(i, 0.0)
                val ts = timestamps.optLong(i, 0L)
                val v = if (volumes != null && !volumes.isNull(i)) volumes.optLong(i, 0L).coerceAtLeast(0L) else 0L
                if (ts > 0L && o > 0.0 && h > 0.0 && l > 0.0 && c > 0.0 &&
                    !o.isNaN() && !h.isNaN() && !l.isNaN() && !c.isNaN()
                ) {
                    list.add(OhlcCandle(ts, o, maxOf(h, o, c), minOf(l, o, c), c, v))
                }
            }
            list
        }.getOrDefault(emptyList())

        val body = httpGet(
            "https://query1.finance.yahoo.com/v8/finance/chart/$enc?interval=$interval&range=$range$pp",
            timeoutMs = 7000,
            accept = "*/*"
        )
        var parsed = if (body != null) parseOhlc(body) else emptyList()

        // During quiet pre-market / weekends, range=1d can return 0 1m bars; fall back to 5d to show last real candles
        if (parsed.isEmpty() && timeframe == CandleTimeframe.M1) {
            val fallbackBody = httpGet(
                "https://query1.finance.yahoo.com/v8/finance/chart/$enc?interval=1m&range=5d$pp",
                timeoutMs = 7000,
                accept = "*/*"
            )
            if (fallbackBody != null) {
                parsed = parseOhlc(fallbackBody)
            }
        }

        if (parsed.isNotEmpty()) {
            ohlcCache[key] = nowMillis to parsed
            parsed.takeLast(maxCandles)
        } else {
            cached?.second?.takeLast(maxCandles).orEmpty()
        }
    }
}
