package com.example.stockclockone

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object WatchlistPrefs {
    private const val PREFS = "stock_clock_one_prefs"
    private const val KEY_ITEMS = "watchlist_items_v2"
    private const val KEY_ACTIVE_ID = "active_item_id"
    private const val KEY_TIMEFRAME = "candle_timeframe"
    private const val KEY_LAST_DAILY_SWEEP = "last_daily_sweep_ms"

    fun loadItems(context: Context): List<WatchlistItem> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_ITEMS, null)
        if (raw.isNullOrBlank()) {
            val defaults = DefaultWatchlist.initialItems()
            saveItems(context, defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val src = runCatching {
                        DataSourceType.valueOf(o.optString("source", "YAHOO"))
                    }.getOrDefault(DataSourceType.YAHOO)
                    val monitored = o.optBoolean("isMonitored", false)
                    val displayed = if (o.has("isDisplayed")) o.optBoolean("isDisplayed", monitored) else monitored
                    add(
                        WatchlistItem(
                            id = o.getString("id"),
                            symbol = o.getString("symbol"),
                            displayName = o.optString("displayName", o.getString("symbol")),
                            exchangeLabel = o.optString("exchangeLabel", "US"),
                            isin = o.optString("isin").takeIf { it.isNotBlank() },
                            mic = o.optString("mic").takeIf { it.isNotBlank() },
                            dataSource = src,
                            isMonitored = monitored,
                            isDisplayed = displayed
                        )
                    )
                }
            }.take(StockClockLimits.MAX_SAVED_ITEMS)
        }.getOrElse { DefaultWatchlist.initialItems() }
    }

    fun saveItems(context: Context, items: List<WatchlistItem>) {
        val arr = JSONArray()
        items.take(StockClockLimits.MAX_SAVED_ITEMS).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("symbol", item.symbol)
                    put("displayName", item.displayName)
                    put("exchangeLabel", item.exchangeLabel)
                    put("isin", item.isin ?: "")
                    put("mic", item.mic ?: "")
                    put("source", item.dataSource.name)
                    put("isMonitored", item.isMonitored)
                    put("isDisplayed", item.isDisplayed)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun getActiveId(context: Context, fallback: String): String {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return sp.getString(KEY_ACTIVE_ID, fallback)?.ifBlank { fallback } ?: fallback
    }

    fun setActiveId(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ID, id)
            .apply()
    }

    fun getTimeframe(context: Context): CandleTimeframe {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_TIMEFRAME, CandleTimeframe.M5.name)
        return runCatching { CandleTimeframe.valueOf(raw ?: "M5") }.getOrDefault(CandleTimeframe.M5)
    }

    fun setTimeframe(context: Context, tf: CandleTimeframe) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TIMEFRAME, tf.name)
            .apply()
    }

    fun getLastDailySweepMs(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_DAILY_SWEEP, 0L)

    fun setLastDailySweepMs(context: Context, ms: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_DAILY_SWEEP, ms)
            .apply()
    }

    fun isCandleEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("candle_enabled", true)

    fun setCandleEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("candle_enabled", enabled)
            .apply()
    }

    fun isCandleSoundEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("candle_sound_enabled", true)

    fun setCandleSoundEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("candle_sound_enabled", enabled)
            .apply()
    }

    fun getHomeZoneId(context: Context): String {
        val detected = HomeClockPresets.detectFromDevice().zoneId
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("home_zone_id", detected)
            ?.ifBlank { detected } ?: detected
    }

    fun getHomeLabel(context: Context): String {
        val detected = HomeClockPresets.detectFromDevice().label
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("home_label", detected)
            ?.ifBlank { detected } ?: detected
    }

    fun setHomeClock(context: Context, zoneId: String, label: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("home_zone_id", zoneId)
            .putString("home_label", label)
            .putBoolean("home_setup_done", true)
            .apply()
    }

    fun isHomeSetupDone(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("home_setup_done", false)

    fun loadExchangeIndices(context: Context): Map<String, ExchangeIndexQuote> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("exchange_indices_v1", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, ExchangeIndexQuote>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = obj.optJSONObject(k) ?: continue
                val value = o.optDouble("value", 0.0)
                if (value > 0.0 && !value.isNaN()) {
                    result[k] = ExchangeIndexQuote(
                        exchangeKey = k,
                        label = o.optString("label", k),
                        symbol = o.optString("symbol", ""),
                        value = value,
                        changePct = o.optDouble("changePct", 0.0),
                        fetchedAtMillis = o.optLong("fetchedAtMillis", 0L)
                    )
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveExchangeIndices(context: Context, map: Map<String, ExchangeIndexQuote>) {
        val obj = JSONObject()
        map.forEach { (k, q) ->
            obj.put(
                k,
                JSONObject().apply {
                    put("label", q.label)
                    put("symbol", q.symbol)
                    put("value", q.value)
                    put("changePct", q.changePct)
                    put("fetchedAtMillis", q.fetchedAtMillis)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("exchange_indices_v1", obj.toString())
            .apply()
    }

    fun getChartMode(context: Context): ChartMode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("chart_mode_v1", ChartMode.LINE.name)
        return runCatching { ChartMode.valueOf(raw ?: "LINE") }.getOrDefault(ChartMode.LINE)
    }

    fun setChartMode(context: Context, mode: ChartMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("chart_mode_v1", mode.name)
            .apply()
    }
}

/**
 * Lightweight local SQLite database storing:
 * 1) Up to 365 days of daily history per instrument (open / mid-session / close / low / high / volume)
 * 2) Latest cached quote per instrument (for instant startup & 24h background tier 21–99)
 */
class StockHistoryDb(context: Context) : SQLiteOpenHelper(context, "stock_clock_one.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_history (
                item_id TEXT NOT NULL,
                trade_date TEXT NOT NULL,
                open_price REAL NOT NULL,
                mid_price REAL,
                close_price REAL NOT NULL,
                low_price REAL NOT NULL,
                high_price REAL NOT NULL,
                volume INTEGER NOT NULL,
                source TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (item_id, trade_date)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_history_date ON daily_history(item_id, trade_date DESC)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS quote_cache (
                item_id TEXT PRIMARY KEY,
                payload TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun saveQuote(quote: InstrumentQuote) {
        val o = JSONObject().apply {
            put("id", quote.id)
            put("symbol", quote.symbol)
            put("name", quote.name)
            put("exchangeLabel", quote.exchangeLabel)
            put("currency", quote.currency)
            put("currentPrice", quote.currentPrice)
            put("prevClose", quote.prevClose)
            put("regularClose", quote.regularClose)
            put("changeAbs", quote.changeAbs)
            put("changePct", quote.changePct)
            put("volume", quote.volume)
            if (quote.turnoverValue != null) put("turnoverValue", quote.turnoverValue)
            put("dayLow", quote.dayLow)
            put("dayHigh", quote.dayHigh)
            put("sessionTag", quote.sessionTag)
            put("isExtendedSession", quote.isExtendedSession)
            put("source", quote.source.name)
            put("quoteTimestampMillis", quote.quoteTimestampMillis)
            put("fetchedAtMillis", quote.fetchedAtMillis)
            put("isStaleDaily", quote.isStaleDaily)
            put("week52Low", quote.week52Low)
            put("week52High", quote.week52High)
            put("resolvedIsin", quote.resolvedIsin ?: "")
        }
        val cv = ContentValues().apply {
            put("item_id", quote.id)
            put("payload", o.toString())
            put("updated_at", quote.fetchedAtMillis)
        }
        writableDatabase.insertWithOnConflict("quote_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadAllQuotes(): Map<String, InstrumentQuote> {
        val result = mutableMapOf<String, InstrumentQuote>()
        val cursor = readableDatabase.rawQuery("SELECT item_id, payload FROM quote_cache", null)
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0)
                val raw = it.getString(1)
                runCatching {
                    val o = JSONObject(raw)
                    val src = runCatching {
                        DataSourceType.valueOf(o.optString("source", "YAHOO"))
                    }.getOrDefault(DataSourceType.YAHOO)
                    val turnover = if (o.has("turnoverValue")) o.optDouble("turnoverValue") else null
                    result[id] = InstrumentQuote(
                        id = o.getString("id"),
                        symbol = o.getString("symbol"),
                        name = o.optString("name", o.getString("symbol")),
                        exchangeLabel = o.optString("exchangeLabel", "US"),
                        currency = o.optString("currency", "USD"),
                        currentPrice = o.optDouble("currentPrice", 0.0),
                        prevClose = o.optDouble("prevClose", 0.0),
                        regularClose = o.optDouble("regularClose", 0.0),
                        changeAbs = o.optDouble("changeAbs", 0.0),
                        changePct = o.optDouble("changePct", 0.0),
                        volume = o.optLong("volume", 0L),
                        turnoverValue = turnover,
                        dayLow = o.optDouble("dayLow", 0.0),
                        dayHigh = o.optDouble("dayHigh", 0.0),
                        sessionTag = o.optString("sessionTag", ""),
                        isExtendedSession = o.optBoolean("isExtendedSession", false),
                        source = src,
                        quoteTimestampMillis = o.optLong("quoteTimestampMillis", 0L),
                        fetchedAtMillis = o.optLong("fetchedAtMillis", 0L),
                        isStaleDaily = o.optBoolean("isStaleDaily", false),
                        week52Low = o.optDouble("week52Low", 0.0),
                        week52High = o.optDouble("week52High", 0.0),
                        resolvedIsin = o.optString("resolvedIsin").takeIf { s -> s.isNotBlank() }
                    )
                }
            }
        }
        return result
    }

    /**
     * Upserts daily history rows while preserving any previously stored mid_price
     * if the incoming row has midPrice == null. Automatically prunes rows older than 365 days.
     */
    fun upsertHistory(points: List<DailyHistoryPoint>, nowMillis: Long) {
        if (points.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (pt in points) {
                val existingMid = queryMidPrice(db, pt.itemId, pt.tradeDate)
                val finalMid = pt.midPrice ?: existingMid
                val cv = ContentValues().apply {
                    put("item_id", pt.itemId)
                    put("trade_date", pt.tradeDate)
                    put("open_price", pt.openPrice)
                    if (finalMid != null) put("mid_price", finalMid) else putNull("mid_price")
                    put("close_price", pt.closePrice)
                    put("low_price", pt.lowPrice)
                    put("high_price", pt.highPrice)
                    put("volume", pt.volume)
                    put("source", pt.source)
                    put("updated_at", nowMillis)
                }
                db.insertWithOnConflict("daily_history", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            val cutoff = LocalDate.now().minusDays(StockClockLimits.HISTORY_RETENTION_DAYS.toLong()).toString()
            db.delete("daily_history", "trade_date < ?", arrayOf(cutoff))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateMidPrice(itemId: String, tradeDate: String, midPrice: Double, nowMillis: Long) {
        if (midPrice <= 0.0) return
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("mid_price", midPrice)
            put("updated_at", nowMillis)
        }
        db.update("daily_history", cv, "item_id = ? AND trade_date = ?", arrayOf(itemId, tradeDate))
    }

    private fun queryMidPrice(db: SQLiteDatabase, itemId: String, tradeDate: String): Double? {
        val c = db.rawQuery(
            "SELECT mid_price FROM daily_history WHERE item_id = ? AND trade_date = ? LIMIT 1",
            arrayOf(itemId, tradeDate)
        )
        c.use {
            if (it.moveToFirst() && !it.isNull(0)) return it.getDouble(0)
        }
        return null
    }

    fun getHistory(itemId: String, maxDays: Int = StockClockLimits.HISTORY_RETENTION_DAYS): List<DailyHistoryPoint> {
        val cutoff = LocalDate.now().minusDays(maxDays.toLong()).toString()
        val rows = mutableListOf<DailyHistoryPoint>()
        val c = readableDatabase.rawQuery(
            """
            SELECT item_id, trade_date, open_price, mid_price, close_price, low_price, high_price, volume, source
            FROM daily_history
            WHERE item_id = ? AND trade_date >= ?
            ORDER BY trade_date DESC
            """.trimIndent(),
            arrayOf(itemId, cutoff)
        )
        c.use {
            while (it.moveToNext()) {
                rows.add(
                    DailyHistoryPoint(
                        itemId = it.getString(0),
                        tradeDate = it.getString(1),
                        openPrice = it.getDouble(2),
                        midPrice = if (it.isNull(3)) null else it.getDouble(3),
                        closePrice = it.getDouble(4),
                        lowPrice = it.getDouble(5),
                        highPrice = it.getDouble(6),
                        volume = it.getLong(7),
                        source = it.getString(8)
                    )
                )
            }
        }
        return rows
    }

    fun countHistoryRows(itemId: String): Int {
        val c = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM daily_history WHERE item_id = ?",
            arrayOf(itemId)
        )
        c.use { return if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun deleteItemData(itemId: String) {
        val db = writableDatabase
        db.delete("daily_history", "item_id = ?", arrayOf(itemId))
        db.delete("quote_cache", "item_id = ?", arrayOf(itemId))
    }
}
