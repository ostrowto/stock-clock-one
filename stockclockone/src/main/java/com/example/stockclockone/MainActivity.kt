package com.example.stockclockone

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class SessionBellSimulation(
    val id: Long,
    val side: String,
    val kind: SessionTransitionKind
)

class MainActivity : ComponentActivity() {
    private val pendingSimulation = mutableStateOf<SessionBellSimulation?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        consumeSimulationIntent(intent)
        setContent {
            StockClockOneTheme {
                StockClockOneScreen(
                    incomingSimulation = pendingSimulation.value,
                    onSimulationConsumed = { pendingSimulation.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeSimulationIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun consumeSimulationIntent(intent: Intent?) {
        val rawKind = intent?.getStringExtra("simulate_session") ?: return
        val kind = when (rawKind.trim().uppercase(Locale.US)) {
            "START", "OPEN" -> SessionTransitionKind.START
            "CLOSE", "END" -> SessionTransitionKind.CLOSE
            else -> return
        }
        val side = intent.getStringExtra("simulate_side")
            ?.trim()
            ?.uppercase(Locale.US)
            ?.takeIf { it == "LEFT" || it == "RIGHT" }
            ?: "RIGHT"
        intent.removeExtra("simulate_session")
        intent.removeExtra("simulate_side")
        pendingSimulation.value = SessionBellSimulation(
            id = System.nanoTime(),
            side = side,
            kind = kind
        )
    }
}

@Composable
fun StockClockOneScreen(
    incomingSimulation: SessionBellSimulation? = null,
    onSimulationConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { StockHistoryDb(context.applicationContext) }

    var watchlist by remember { mutableStateOf(WatchlistPrefs.loadItems(context)) }
    var activeId by remember {
        mutableStateOf(WatchlistPrefs.getActiveId(context, watchlist.firstOrNull()?.id ?: "AAPL"))
    }
    var homeZoneId by remember { mutableStateOf(WatchlistPrefs.getHomeZoneId(context)) }
    var homeLabel by remember { mutableStateOf(WatchlistPrefs.getHomeLabel(context)) }
    var showHomeSetupDialog by remember { mutableStateOf(!WatchlistPrefs.isHomeSetupDone(context)) }

    var selectedTimeframe by remember { mutableStateOf(WatchlistPrefs.getTimeframe(context)) }
    var chartMode by remember { mutableStateOf(WatchlistPrefs.getChartMode(context)) }
    var candleEnabled by remember { mutableStateOf(WatchlistPrefs.isCandleEnabled(context)) }
    var candleSoundEnabled by remember { mutableStateOf(WatchlistPrefs.isCandleSoundEnabled(context)) }
    // If restored in CANDLES mode, start hard-locked immediately (no 10s auto-rotation)
    var autoCyclePaused by remember { mutableStateOf(chartMode == ChartMode.CANDLES) }
    var savedLineAutoCyclePaused by remember { mutableStateOf(false) }
    var savedLineTimeframe by remember { mutableStateOf(selectedTimeframe) }

    var accordionExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var historyLoading by remember { mutableStateOf(false) }
    var activeHistoryRows by remember { mutableStateOf<List<DailyHistoryPoint>>(emptyList()) }
    var dailySweepRunning by remember { mutableStateOf(false) }

    val quotesMap = remember {
        mutableStateMapOf<String, InstrumentQuote>().apply {
            putAll(db.loadAllQuotes())
        }
    }
    val optionsMap = remember { mutableStateMapOf<String, OptionsSnapshot>() }
    val indicesMap = remember {
        mutableStateMapOf<String, ExchangeIndexQuote>().apply {
            putAll(WatchlistPrefs.loadExchangeIndices(context))
        }
    }
    var activeCandles by remember { mutableStateOf<List<OhlcCandle>>(emptyList()) }
    var nowMillis by remember { mutableLongStateOf(NtpTimeProvider.nowAtomicMillis()) }
    var candleNowMillis by remember { mutableLongStateOf(NtpTimeProvider.nowAtomicMillis()) }

    val activeItem = remember(watchlist, activeId) {
        watchlist.find { it.id == activeId } ?: watchlist.firstOrNull() ?: DefaultWatchlist.initialItems().first()
    }
    val activeProfile = remember(activeItem) { ExchangeSessionEngine.resolveProfile(activeItem) }
    val sessionStatus = remember(activeProfile, nowMillis / 1000L) {
        ExchangeSessionEngine.evaluateSession(activeProfile, nowMillis)
    }
    val homeExchangeProfile = remember(homeZoneId) {
        val preset = HomeClockPresets.all.find { it.zoneId.equals(homeZoneId, ignoreCase = true) }
            ?: HomeClockPresets.detectFromDevice(homeZoneId)
        val syntheticItem = when (preset.defaultExchangeTag) {
            "GPW" -> WatchlistItem("HOME", "PKN.WA", "GPW", "GPW")
            "XETR" -> WatchlistItem("HOME", "SAP.DE", "XETR", "XETR")
            "TSE" -> WatchlistItem("HOME", "7203.T", "TSE", "TSE")
            "KRX" -> WatchlistItem("HOME", "005930.KS", "KRX", "KRX")
            "TADAWUL" -> WatchlistItem("HOME", "2222.SR", "TADAWUL", "TADAWUL")
            "LSE" -> WatchlistItem("HOME", "VOD.L", "LSE", "LSE")
            "EPA" -> WatchlistItem("HOME", "MC.PA", "EPA", "EPA")
            "SIX" -> WatchlistItem("HOME", "NESN.SW", "SIX", "SIX")
            "STO" -> WatchlistItem("HOME", "VOLV-B.ST", "STO", "STO")
            else -> WatchlistItem("HOME", "SPY", "NYSE", "NYSE")
        }
        ExchangeSessionEngine.resolveProfile(syntheticItem)
    }
    val homeSessionStatus = remember(homeExchangeProfile, nowMillis / 1000L) {
        ExchangeSessionEngine.evaluateSession(homeExchangeProfile, nowMillis)
    }
    val candleProgress = remember(activeProfile, selectedTimeframe, nowMillis / 1000L, candleEnabled) {
        ExchangeSessionEngine.evaluateCandleProgress(activeProfile, selectedTimeframe, nowMillis, candleEnabled)
    }

    // Three-tier candle audio cue: weakest at 50%, medium at 90% (10% left), strongest at candle close
    var lastObservedCandleKey by remember(activeItem.id, selectedTimeframe) { mutableLongStateOf(0L) }
    LaunchedEffect(candleProgress.candleKey, candleProgress.elapsedSeconds, candleEnabled, candleSoundEnabled) {
        if (!candleEnabled || !candleProgress.isSessionActive || candleProgress.candleKey == 0L) {
            return@LaunchedEffect
        }
        val key = candleProgress.candleKey
        val idStr = "${activeItem.id}_${selectedTimeframe.name}_$key"
        val prevKey = lastObservedCandleKey
        if (prevKey != 0L && key > prevKey) {
            val isStrongDouble = selectedTimeframe != CandleTimeframe.M1 ||
                (((key / 60L) % 5L) == 0L)
            CandleSoundPlayer.playEndCandle(
                candleId = "${activeItem.id}_${selectedTimeframe.name}_$prevKey",
                isStrongDouble = isStrongDouble,
                isMuted = !candleSoundEnabled
            )
        }
        lastObservedCandleKey = key

        val halfSec = candleProgress.totalSeconds / 2L
        val tenPctElapsed = (candleProgress.totalSeconds * 9L) / 10L
        if (halfSec >= 5L && candleProgress.elapsedSeconds in halfSec..(halfSec + 1L)) {
            CandleSoundPlayer.playHalfCandle(
                candleId = idStr,
                isMuted = !candleSoundEnabled
            )
        }
        if (candleProgress.totalSeconds >= 20L &&
            tenPctElapsed > halfSec + 1L &&
            candleProgress.elapsedSeconds in tenPctElapsed..(tenPctElapsed + 1L)
        ) {
            CandleSoundPlayer.playTenPercentWarning(
                candleId = idStr,
                isMuted = !candleSoundEnabled
            )
        }
    }

    fun selectActive(item: WatchlistItem, fetchNow: Boolean) {
        activeId = item.id
        WatchlistPrefs.setActiveId(context, item.id)
        if (fetchNow) {
            scope.launch {
                val fresh = StockDataEngine.fetchQuote(item, NtpTimeProvider.nowAtomicMillis())
                if (fresh != null) {
                    quotesMap[item.id] = fresh
                    db.saveQuote(fresh)
                }
            }
        }
    }

    fun stepTicker(delta: Int) {
        val cycleList = watchlist.filter { it.isDisplayed }.ifEmpty { watchlist }
        if (cycleList.size <= 1) return
        val currentId = activeId
        val idx = cycleList.indexOfFirst { it.id == currentId }
        val nextIdx = when {
            idx >= 0 -> (idx + delta + cycleList.size) % cycleList.size
            delta >= 0 -> 0
            else -> cycleList.lastIndex
        }
        // Do NOT re-fetch on cycle/zone tap — instant switch from cached data!
        selectActive(cycleList[nextIdx], fetchNow = false)
    }

    fun toggleDisplay(item: WatchlistItem) {
        val updated = watchlist.map {
            if (it.id == item.id) it.copy(isDisplayed = !it.isDisplayed) else it
        }
        watchlist = updated
        WatchlistPrefs.saveItems(context, updated)
        val newState = !item.isDisplayed
        Toast.makeText(
            context,
            if (newState) "${item.symbol}: included in rotation" else "${item.symbol}: hidden from rotation",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun refreshHistoryFor(item: WatchlistItem, force: Boolean = false) {
        scope.launch {
            val cachedCount = db.countHistoryRows(item.id)
            if (!force && cachedCount >= 20) {
                activeHistoryRows = db.getHistory(item.id)
                return@launch
            }
            historyLoading = true
            val fetched = StockDataEngine.fetchYearlyHistory(item)
            if (fetched.isNotEmpty()) {
                db.upsertHistory(fetched, NtpTimeProvider.nowAtomicMillis())
            }
            activeHistoryRows = db.getHistory(item.id)
            historyLoading = false
        }
    }

    fun toggleMonitor(item: WatchlistItem) {
        val currentMonitored = watchlist.count { it.isMonitored }
        if (!item.isMonitored && currentMonitored >= StockClockLimits.MAX_MONITORED_ITEMS) {
            Toast.makeText(
                context,
                "Limit: max ${StockClockLimits.MAX_MONITORED_ITEMS} tracked ★ items. Remaining items update every 24h.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val updated = watchlist.map {
            if (it.id == item.id) it.copy(isMonitored = !it.isMonitored) else it
        }
        watchlist = updated
        WatchlistPrefs.saveItems(context, updated)
    }

    fun removeItem(item: WatchlistItem) {
        if (watchlist.size <= 1) {
            Toast.makeText(context, "Keep at least 1 instrument in your watchlist.", Toast.LENGTH_SHORT).show()
            return
        }
        val updated = watchlist.filterNot { it.id == item.id }
        watchlist = updated
        WatchlistPrefs.saveItems(context, updated)
        quotesMap.remove(item.id)
        db.deleteItemData(item.id)
        if (activeId == item.id) {
            activeId = updated.first().id
            WatchlistPrefs.setActiveId(context, activeId)
        }
    }

    fun runDailySweep(force: Boolean = false) {
        if (dailySweepRunning) return
        val lastSweep = WatchlistPrefs.getLastDailySweepMs(context)
        val now = NtpTimeProvider.nowAtomicMillis()
        if (!force && lastSweep > 0L && (now - lastSweep) < StockClockLimits.DAILY_SWEEP_INTERVAL_MS) {
            return
        }
        dailySweepRunning = true
        scope.launch {
            val targets = watchlist.filter { it.id != activeId }
            for (item in targets) {
                val existing = quotesMap[item.id]
                val stale = existing == null || (NtpTimeProvider.nowAtomicMillis() - existing.fetchedAtMillis) >= StockClockLimits.DAILY_SWEEP_INTERVAL_MS
                if (force || stale) {
                    val q = StockDataEngine.fetchQuote(item, NtpTimeProvider.nowAtomicMillis())
                    if (q != null) {
                        val saved = if (!item.isMonitored) q.copy(isStaleDaily = true) else q
                        quotesMap[item.id] = saved
                        db.saveQuote(saved)
                    }
                    delay(1_800L)
                }
            }
            WatchlistPrefs.setLastDailySweepMs(context, NtpTimeProvider.nowAtomicMillis())
            dailySweepRunning = false
        }
    }

    // 1. Silent atomic NTP sync loop (startup + every 15 min)
    LaunchedEffect(Unit) {
        while (isActive) {
            NtpTimeProvider.sync()
            nowMillis = NtpTimeProvider.nowAtomicMillis()
            delay(15L * 60L * 1000L)
        }
    }

    // 2. 1-second atomic clock tick
    LaunchedEffect(Unit) {
        while (isActive) {
            nowMillis = NtpTimeProvider.nowAtomicMillis()
            if (!candleEnabled) {
                candleNowMillis = nowMillis
            }
            val millisToNextSecond = (1000L - (nowMillis % 1000L)).coerceIn(50L, 1000L)
            delay(millisToNextSecond)
        }
    }

    // 2b. Smooth sub-second tick exclusively for the candle bar (40ms for hundredths on 1m/5m, 100ms on 1H/1D)
    LaunchedEffect(candleEnabled, selectedTimeframe) {
        if (!candleEnabled) return@LaunchedEffect
        val stepMs = if (selectedTimeframe.minutes <= 10) 40L else 100L
        while (isActive) {
            candleNowMillis = NtpTimeProvider.nowAtomicMillis()
            delay(stepMs)
        }
    }

    // 3. Auto-advance Hero ticker every 10 seconds across DISPLAYED items (resets on manual switch)
    val displayedCount = remember(watchlist) { watchlist.count { it.isDisplayed }.let { if (it == 0) watchlist.size else it } }
    LaunchedEffect(activeId, autoCyclePaused, accordionExpanded, showAddDialog, showHistoryDialog, showHomeSetupDialog, displayedCount) {
        if (autoCyclePaused || accordionExpanded || showAddDialog || showHistoryDialog || showHomeSetupDialog || displayedCount <= 1) {
            return@LaunchedEffect
        }
        delay(10_000L)
        stepTicker(delta = 1)
    }

    // 3b. Monitor dominant Call/Put options (Deutsche Börse / Onvista warrants or US Yahoo options chain, 15m cache)
    LaunchedEffect(activeItem.id, autoCyclePaused) {
        val snap = StockDataEngine.fetchOptionsSnapshot(activeItem, NtpTimeProvider.nowAtomicMillis(), force = false)
        if (snap != null) {
            optionsMap[activeItem.id] = snap
        }
        if (autoCyclePaused) {
            while (isActive) {
                delay(15L * 60L * 1000L)
                val refreshed = StockDataEngine.fetchOptionsSnapshot(activeItem, NtpTimeProvider.nowAtomicMillis(), force = true)
                if (refreshed != null) {
                    optionsMap[activeItem.id] = refreshed
                }
            }
        }
    }

    // 3c. Fetch & persist home + active exchange benchmark indices (keeps EOD value when closed)
    val homeIndexKey = remember(homeExchangeProfile) { StockDataEngine.exchangeIndexKey(homeExchangeProfile) }
    val activeIndexKey = remember(activeProfile) { StockDataEngine.exchangeIndexKey(activeProfile) }
    LaunchedEffect(homeIndexKey, activeIndexKey, homeSessionStatus.isTradingActive, sessionStatus.isTradingActive) {
        while (isActive) {
            val tNow = NtpTimeProvider.nowAtomicMillis()
            var changed = false
            val hIdx = StockDataEngine.fetchExchangeIndex(
                profile = homeExchangeProfile,
                nowMillis = tNow,
                isOpen = homeSessionStatus.isTradingActive
            )
            if (hIdx != null && indicesMap[hIdx.exchangeKey] != hIdx) {
                indicesMap[hIdx.exchangeKey] = hIdx
                changed = true
            }
            if (activeIndexKey != null && activeIndexKey != homeIndexKey) {
                val aIdx = StockDataEngine.fetchExchangeIndex(
                    profile = activeProfile,
                    nowMillis = NtpTimeProvider.nowAtomicMillis(),
                    isOpen = sessionStatus.isTradingActive
                )
                if (aIdx != null && indicesMap[aIdx.exchangeKey] != aIdx) {
                    indicesMap[aIdx.exchangeKey] = aIdx
                    changed = true
                }
            }
            if (changed) {
                WatchlistPrefs.saveExchangeIndices(context, indicesMap.toMap())
            }
            val anyOpen = homeSessionStatus.isTradingActive || sessionStatus.isTradingActive
            delay(if (anyOpen) 60_000L else 10L * 60L * 1000L)
        }
    }

    // 4. Active instrument polling — runs actively when paused (HOLD), avoids hammering during 10s cycling
    LaunchedEffect(activeItem.id, autoCyclePaused) {
        activeHistoryRows = db.getHistory(activeItem.id)
        if (!autoCyclePaused) {
            // During auto-cycle: do NOT fetch on switch unless completely missing or older than 10 min
            val existing = quotesMap[activeItem.id]
            val isVeryStale = existing == null || (NtpTimeProvider.nowAtomicMillis() - existing.fetchedAtMillis) > 10L * 60L * 1000L
            if (isVeryStale) {
                val q = StockDataEngine.fetchQuote(activeItem, NtpTimeProvider.nowAtomicMillis())
                if (q != null) {
                    quotesMap[activeItem.id] = q
                    db.saveQuote(q)
                }
            }
            return@LaunchedEffect
        }

        if (activeHistoryRows.size < 20) {
            refreshHistoryFor(activeItem, force = false)
        }
        while (isActive) {
            val tNow = NtpTimeProvider.nowAtomicMillis()
            val q = StockDataEngine.fetchQuote(activeItem, tNow)
            if (q != null) {
                quotesMap[activeItem.id] = q
                db.saveQuote(q)
                if (StockDataEngine.isAroundMidSession(activeItem, tNow)) {
                    val zone = ZoneId.of(ExchangeSessionEngine.resolveProfile(activeItem).zoneId)
                    val tradeDate = Instant.ofEpochMilli(tNow).atZone(zone).toLocalDate().toString()
                    db.updateMidPrice(activeItem.id, tradeDate, q.currentPrice, tNow)
                }
            }
            val openNow = ExchangeSessionEngine.evaluateSession(
                ExchangeSessionEngine.resolveProfile(activeItem),
                NtpTimeProvider.nowAtomicMillis()
            ).isTradingActive
            delay(if (openNow) StockClockLimits.ACTIVE_POLL_OPEN_MS else StockClockLimits.ACTIVE_POLL_CLOSED_MS)
        }
    }

    // 4b. Fetch zoomed OHLC candles (<= 10 candles) when candlestick chart mode is active
    LaunchedEffect(activeItem.id, selectedTimeframe, chartMode, autoCyclePaused) {
        if (chartMode != ChartMode.CANDLES) return@LaunchedEffect
        activeCandles = emptyList()
        val pollMs = when (selectedTimeframe) {
            CandleTimeframe.M1 -> 15_000L
            CandleTimeframe.M5 -> 30_000L
            CandleTimeframe.H1 -> 120_000L
            CandleTimeframe.D1 -> 15L * 60L * 1000L
        }
        val fetched = StockDataEngine.fetchOhlcCandles(
            symbol = activeItem.symbol,
            timeframe = selectedTimeframe,
            nowMillis = NtpTimeProvider.nowAtomicMillis(),
            maxCandles = 10,
            force = false
        )
        if (fetched.isNotEmpty()) {
            activeCandles = fetched
        }
        if (!autoCyclePaused) return@LaunchedEffect
        while (isActive) {
            delay(pollMs)
            val refreshed = StockDataEngine.fetchOhlcCandles(
                symbol = activeItem.symbol,
                timeframe = selectedTimeframe,
                nowMillis = NtpTimeProvider.nowAtomicMillis(),
                maxCandles = 10,
                force = false
            )
            if (refreshed.isNotEmpty()) {
                activeCandles = refreshed
            }
        }
    }

    // 5. Refresh tracked (★, max 20) politely when accordion is expanded
    LaunchedEffect(accordionExpanded) {
        if (accordionExpanded) {
            val monitoredOthers = watchlist
                .filter { it.isMonitored && it.id != activeItem.id }
                .take(StockClockLimits.MAX_MONITORED_ITEMS - 1)
            for (item in monitoredOthers) {
                val tNow = NtpTimeProvider.nowAtomicMillis()
                val existing = quotesMap[item.id]
                if (existing == null || tNow - existing.fetchedAtMillis > 45_000L) {
                    val q = StockDataEngine.fetchQuote(item, tNow)
                    if (q != null) {
                        quotesMap[item.id] = q
                        db.saveQuote(q)
                    }
                    delay(450L)
                }
            }
        }
    }

    // 6. Gentle 24h sweep for uncached / tier 21–99 items
    LaunchedEffect(Unit) {
        delay(3_500L)
        runDailySweep(force = false)
    }

    // One-shot session open/close bell simulation trigger (driven via Intent extra)
    var activeSim by remember { mutableStateOf<SessionBellSimulation?>(null) }
    var activeSimSec by remember { mutableStateOf(0) }
    LaunchedEffect(incomingSimulation?.id) {
        if (incomingSimulation != null) {
            activeSim = incomingSimulation
            onSimulationConsumed()
        }
    }
    LaunchedEffect(activeSim?.id) {
        if (activeSim == null) return@LaunchedEffect
        for (sec in 10 downTo 1) {
            activeSimSec = sec
            delay(1_000L)
        }
        activeSimSec = 0
        activeSim = null
    }
    val displaySessionStatus = remember(sessionStatus, activeSim, activeSimSec) {
        val sim = activeSim
        if (sim != null && sim.side == "RIGHT" && activeSimSec > 0) {
            sessionStatus.copy(transitionKind = sim.kind, transitionSecondsLeft = activeSimSec)
        } else {
            sessionStatus
        }
    }
    val displayHomeSessionStatus = remember(homeSessionStatus, activeSim, activeSimSec) {
        val sim = activeSim
        if (sim != null && sim.side == "LEFT" && activeSimSec > 0) {
            homeSessionStatus.copy(transitionKind = sim.kind, transitionSecondsLeft = activeSimSec)
        } else {
            homeSessionStatus
        }
    }

    StockClockOneContent(
        activeItem = activeItem,
        activeQuote = quotesMap[activeItem.id],
        activeOptions = optionsMap[activeItem.id],
        profile = activeProfile,
        sessionStatus = displaySessionStatus,
        activeIndex = activeIndexKey?.let { indicesMap[it] },
        homeProfile = homeExchangeProfile,
        homeSessionStatus = displayHomeSessionStatus,
        homeIndex = homeIndexKey?.let { indicesMap[it] },
        candleProgress = candleProgress,
        selectedTimeframe = selectedTimeframe,
        chartMode = chartMode,
        activeCandles = activeCandles,
        candleEnabled = candleEnabled,
        candleSoundEnabled = candleSoundEnabled,
        autoCyclePaused = autoCyclePaused,
        homeZoneId = homeZoneId,
        homeLabel = homeLabel,
        nowMillis = nowMillis,
        candleNowMillis = candleNowMillis,
        watchlist = watchlist,
        quotesMap = quotesMap,
        accordionExpanded = accordionExpanded,
        dailySweepRunning = dailySweepRunning,
        onSelectTimeframe = {
            selectedTimeframe = it
            WatchlistPrefs.setTimeframe(context, it)
        },
        onToggleChartMode = {
            if (chartMode == ChartMode.LINE) {
                // Entering CANDLES: save LINE state, switch bottom bar to 1m, and hard-lock rotation
                savedLineAutoCyclePaused = autoCyclePaused
                savedLineTimeframe = selectedTimeframe
                chartMode = ChartMode.CANDLES
                selectedTimeframe = CandleTimeframe.M1
                autoCyclePaused = true
                WatchlistPrefs.setChartMode(context, chartMode)
                WatchlistPrefs.setTimeframe(context, selectedTimeframe)
            } else {
                // Returning to LINE: restore previous rotation state and bottom bar timeframe
                chartMode = ChartMode.LINE
                selectedTimeframe = savedLineTimeframe
                autoCyclePaused = savedLineAutoCyclePaused
                WatchlistPrefs.setChartMode(context, chartMode)
                WatchlistPrefs.setTimeframe(context, selectedTimeframe)
            }
        },
        onToggleCandleEnabled = {
            candleEnabled = !candleEnabled
            WatchlistPrefs.setCandleEnabled(context, candleEnabled)
        },
        onToggleCandleSound = {
            candleSoundEnabled = !candleSoundEnabled
            WatchlistPrefs.setCandleSoundEnabled(context, candleSoundEnabled)
        },
        onToggleAccordion = { accordionExpanded = !accordionExpanded },
        onSelectItem = {
            selectActive(it, fetchNow = true)
            autoCyclePaused = true
            accordionExpanded = false
        },
        onNextItem = { stepTicker(delta = 1) },
        onPrevItem = { stepTicker(delta = -1) },
        onToggleHold = {
            if (chartMode == ChartMode.CANDLES) {
                Toast.makeText(
                    context,
                    "Locked in CANDLES mode — tap top-center for LINE",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                autoCyclePaused = !autoCyclePaused
            }
        },
        onToggleMonitor = { toggleMonitor(it) },
        onToggleDisplay = { toggleDisplay(it) },
        onRemoveItem = { removeItem(it) },
        onOpenAdd = { showAddDialog = true },
        onOpenHistory = {
            showHistoryDialog = true
            refreshHistoryFor(activeItem, force = false)
        },
        onOpenHomeSetup = { showHomeSetupDialog = true },
        onRefreshAll24h = {
            Toast.makeText(context, "Refreshing ${watchlist.size} instruments politely…", Toast.LENGTH_SHORT).show()
            runDailySweep(force = true)
        }
    )

    if (showHomeSetupDialog) {
        HomeSetupDialog(
            currentZoneId = homeZoneId,
            currentLabel = homeLabel,
            isFirstRun = !WatchlistPrefs.isHomeSetupDone(context),
            onDismiss = { showHomeSetupDialog = false },
            onSave = { zoneId, label, preferredExchange ->
                homeZoneId = zoneId
                homeLabel = label
                WatchlistPrefs.setHomeClock(context, zoneId, label)
                showHomeSetupDialog = false
                if (!preferredExchange.isNullOrBlank()) {
                    val match = watchlist.firstOrNull { item ->
                        when (preferredExchange) {
                            "US" -> item.exchangeLabel in listOf("NYSE", "NASDAQ", "US")
                            else -> item.exchangeLabel.equals(preferredExchange, ignoreCase = true)
                        }
                    }
                    if (match != null) {
                        selectActive(match, fetchNow = true)
                    }
                }
            }
        )
    }

    if (showAddDialog) {
        AddInstrumentDialog(
            savedCount = watchlist.size,
            monitoredCount = watchlist.count { it.isMonitored },
            onDismiss = { showAddDialog = false },
            onAdd = { suggestion ->
                val newId = if (suggestion.dataSource == DataSourceType.DEUTSCHE_BOERSE && suggestion.mic != null && suggestion.isin != null) {
                    "${suggestion.mic}:${suggestion.isin}"
                } else {
                    suggestion.symbol.uppercase(Locale.US)
                }
                if (watchlist.any { it.id == newId }) {
                    Toast.makeText(context, "${suggestion.symbol} is already on your watchlist.", Toast.LENGTH_SHORT).show()
                    showAddDialog = false
                    return@AddInstrumentDialog
                }
                val canAutoMonitor = watchlist.count { it.isMonitored } < StockClockLimits.MAX_MONITORED_ITEMS
                val item = WatchlistItem(
                    id = newId,
                    symbol = suggestion.symbol,
                    displayName = suggestion.name,
                    exchangeLabel = suggestion.exchangeLabel,
                    isin = suggestion.isin,
                    mic = suggestion.mic,
                    dataSource = suggestion.dataSource,
                    isMonitored = canAutoMonitor,
                    isDisplayed = true
                )
                val updated = (watchlist + item).take(StockClockLimits.MAX_SAVED_ITEMS)
                watchlist = updated
                WatchlistPrefs.saveItems(context, updated)
                showAddDialog = false
                autoCyclePaused = true
                selectActive(item, fetchNow = true)
                refreshHistoryFor(item, force = true)
                val tierMsg = if (canAutoMonitor) "added to tracked ★" else "saved (24h refresh)"
                Toast.makeText(context, "${item.symbol}: $tierMsg", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showHistoryDialog) {
        History1YearDialog(
            item = activeItem,
            currency = quotesMap[activeItem.id]?.currency ?: "USD",
            rows = activeHistoryRows,
            isLoading = historyLoading,
            onRefresh = { refreshHistoryFor(activeItem, force = true) },
            onDismiss = { showHistoryDialog = false }
        )
    }
}

@Composable
fun StockClockOneContent(
    activeItem: WatchlistItem,
    activeQuote: InstrumentQuote?,
    activeOptions: OptionsSnapshot?,
    profile: ExchangeProfile,
    sessionStatus: SessionStatus,
    activeIndex: ExchangeIndexQuote?,
    homeProfile: ExchangeProfile,
    homeSessionStatus: SessionStatus,
    homeIndex: ExchangeIndexQuote?,
    candleProgress: CandleProgress,
    selectedTimeframe: CandleTimeframe,
    chartMode: ChartMode,
    activeCandles: List<OhlcCandle>,
    candleEnabled: Boolean,
    candleSoundEnabled: Boolean,
    autoCyclePaused: Boolean,
    homeZoneId: String,
    homeLabel: String,
    nowMillis: Long,
    candleNowMillis: Long,
    watchlist: List<WatchlistItem>,
    quotesMap: Map<String, InstrumentQuote>,
    accordionExpanded: Boolean,
    dailySweepRunning: Boolean,
    onSelectTimeframe: (CandleTimeframe) -> Unit,
    onToggleChartMode: () -> Unit,
    onToggleCandleEnabled: () -> Unit,
    onToggleCandleSound: () -> Unit,
    onToggleAccordion: () -> Unit,
    onSelectItem: (WatchlistItem) -> Unit,
    onNextItem: () -> Unit,
    onPrevItem: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleMonitor: (WatchlistItem) -> Unit,
    onToggleDisplay: (WatchlistItem) -> Unit,
    onRemoveItem: (WatchlistItem) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHomeSetup: () -> Unit,
    onRefreshAll24h: () -> Unit
) {
    val bgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(ScoColors.NavyDeep, ScoColors.NavyDarkest)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

        if (isLandscape) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (accordionExpanded) {
                    WatchlistAccordionCard(
                        watchlist = watchlist,
                        activeId = activeItem.id,
                        quotesMap = quotesMap,
                        expanded = true,
                        dailySweepRunning = dailySweepRunning,
                        onToggleExpand = onToggleAccordion,
                        onSelectItem = onSelectItem,
                        onToggleMonitor = onToggleMonitor,
                        onToggleDisplay = onToggleDisplay,
                        onRemoveItem = onRemoveItem,
                        onOpenAdd = onOpenAdd,
                        onOpenHistory = onOpenHistory,
                        onOpenHomeSetup = onOpenHomeSetup,
                        onRefreshAll24h = onRefreshAll24h,
                        maxListHeight = 260.dp,
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // LEFT COLUMN: HUGE Dual Clocks w/ per-exchange status vertically + ultra-slim Switcher
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            DualClockSessionCard(
                                homeZoneId = homeZoneId,
                                homeLabel = homeLabel,
                                homeProfile = homeProfile,
                                homeSessionStatus = homeSessionStatus,
                                homeIndex = homeIndex,
                                profile = profile,
                                sessionStatus = sessionStatus,
                                activeIndex = activeIndex,
                                nowMillis = nowMillis,
                                compact = true,
                                onOpenHomeSetup = onOpenHomeSetup,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            WatchlistAccordionCard(
                                watchlist = watchlist,
                                activeId = activeItem.id,
                                quotesMap = quotesMap,
                                expanded = false,
                                dailySweepRunning = dailySweepRunning,
                                onToggleExpand = onToggleAccordion,
                                onSelectItem = onSelectItem,
                                onToggleMonitor = onToggleMonitor,
                                onToggleDisplay = onToggleDisplay,
                                onRemoveItem = onRemoveItem,
                                onOpenAdd = onOpenAdd,
                                onOpenHistory = onOpenHistory,
                                onOpenHomeSetup = onOpenHomeSetup,
                                onRefreshAll24h = onRefreshAll24h,
                                maxListHeight = 150.dp,
                                compact = true
                            )
                        }

                        // RIGHT COLUMN: Hero card with bigger ticker/price, green/red flash, Put/Call, & chart-only 3-zone control
                        Column(modifier = Modifier.weight(1.26f)) {
                            HeroInstrumentCard(
                                item = activeItem,
                                quote = activeQuote,
                                options = activeOptions,
                                sessionStatus = sessionStatus,
                                chartMode = chartMode,
                                candles = activeCandles,
                                timeframe = selectedTimeframe,
                                nowMillis = nowMillis,
                                autoCyclePaused = autoCyclePaused,
                                compact = true,
                                onNextItem = onNextItem,
                                onPrevItem = onPrevItem,
                                onToggleHold = onToggleHold,
                                onToggleChartMode = onToggleChartMode,
                                onOpenHistory = onOpenHistory,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    CandleCountdownCard(
                        candleProgress = candleProgress,
                        candleNowMillis = candleNowMillis,
                        selectedTimeframe = selectedTimeframe,
                        candleEnabled = candleEnabled,
                        candleSoundEnabled = candleSoundEnabled,
                        onSelectTimeframe = onSelectTimeframe,
                        onToggleCandleEnabled = onToggleCandleEnabled,
                        onToggleCandleSound = onToggleCandleSound,
                        fullWidthBar = true
                    )
                }
            }
        } else {
            // Portrait layout: +20% taller chart and blocks distributed cleanly across full screen height
            val portraitMinHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!accordionExpanded) Modifier.heightIn(min = portraitMinHeight) else Modifier)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = if (!accordionExpanded) {
                    Arrangement.SpaceBetween
                } else {
                    Arrangement.spacedBy(10.dp)
                }
            ) {
                DualClockSessionCard(
                    homeZoneId = homeZoneId,
                    homeLabel = homeLabel,
                    homeProfile = homeProfile,
                    homeSessionStatus = homeSessionStatus,
                    homeIndex = homeIndex,
                    profile = profile,
                    sessionStatus = sessionStatus,
                    activeIndex = activeIndex,
                    nowMillis = nowMillis,
                    compact = false,
                    onOpenHomeSetup = onOpenHomeSetup
                )

                HeroInstrumentCard(
                    item = activeItem,
                    quote = activeQuote,
                    options = activeOptions,
                    sessionStatus = sessionStatus,
                    chartMode = chartMode,
                    candles = activeCandles,
                    timeframe = selectedTimeframe,
                    nowMillis = nowMillis,
                    autoCyclePaused = autoCyclePaused,
                    compact = false,
                    onNextItem = onNextItem,
                    onPrevItem = onPrevItem,
                    onToggleHold = onToggleHold,
                    onToggleChartMode = onToggleChartMode,
                    onOpenHistory = onOpenHistory
                )

                WatchlistAccordionCard(
                    watchlist = watchlist,
                    activeId = activeItem.id,
                    quotesMap = quotesMap,
                    expanded = accordionExpanded,
                    dailySweepRunning = dailySweepRunning,
                    onToggleExpand = onToggleAccordion,
                    onSelectItem = onSelectItem,
                    onToggleMonitor = onToggleMonitor,
                    onToggleDisplay = onToggleDisplay,
                    onRemoveItem = onRemoveItem,
                    onOpenAdd = onOpenAdd,
                    onOpenHistory = onOpenHistory,
                    onOpenHomeSetup = onOpenHomeSetup,
                    onRefreshAll24h = onRefreshAll24h,
                    maxListHeight = 290.dp
                )

                CandleCountdownCard(
                    candleProgress = candleProgress,
                    candleNowMillis = candleNowMillis,
                    selectedTimeframe = selectedTimeframe,
                    candleEnabled = candleEnabled,
                    candleSoundEnabled = candleSoundEnabled,
                    onSelectTimeframe = onSelectTimeframe,
                    onToggleCandleEnabled = onToggleCandleEnabled,
                    onToggleCandleSound = onToggleCandleSound,
                    fullWidthBar = false
                )
            }
        }
    }
}

@Composable
private fun DualClockSessionCard(
    homeZoneId: String,
    homeLabel: String,
    homeProfile: ExchangeProfile,
    homeSessionStatus: SessionStatus,
    homeIndex: ExchangeIndexQuote?,
    profile: ExchangeProfile,
    sessionStatus: SessionStatus,
    activeIndex: ExchangeIndexQuote?,
    nowMillis: Long,
    compact: Boolean,
    onOpenHomeSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH) }
    val homeZone = remember(homeZoneId) {
        runCatching { ZoneId.of(homeZoneId) }.getOrDefault(ZoneId.systemDefault())
    }
    val homeNow = remember(nowMillis / 1000L, homeZone) {
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), homeZone)
    }
    val exZone = remember(profile.zoneId) { ZoneId.of(profile.zoneId) }
    val exchangeNow = remember(nowMillis / 1000L, profile.zoneId) {
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), exZone)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .background(ScoColors.NavyCard)
            .border(1.dp, ScoColors.NavyBorder.copy(alpha = 0.75f), RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .clickable { onOpenHomeSetup() }
            .padding(horizontal = if (compact) 5.dp else 5.dp, vertical = if (compact) 4.dp else 12.dp)
    ) {
        // Responsive bolder HH:mm with compact bottom-aligned :ss (extra large in portrait too!)
        val hmFontSp = remember(maxWidth, compact) {
            if (compact) {
                (maxWidth.value * 0.136f).coerceIn(36f, 56f).sp
            } else {
                (maxWidth.value * 0.148f).coerceIn(48f, 60f).sp
            }
        }
        val secFontSp = remember(hmFontSp, compact) {
            val scale = if (compact) 0.27f else 0.24f
            (hmFontSp.value * scale).coerceIn(11f, 15f).sp
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT COLUMN: Local/Home clock + Exchange Index + vertical status & countdown
            ExchangeClockColumn(
                title = "$homeLabel ▾",
                exchangeTag = homeProfile.code,
                zdt = homeNow,
                dateFmt = dateFmt,
                status = homeSessionStatus,
                indexQuote = homeIndex,
                hmFontSp = hmFontSp,
                secFontSp = secFontSp,
                compact = compact,
                modifier = Modifier
                    .weight(1f)
                    .then(if (compact) Modifier.fillMaxHeight() else Modifier)
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .then(if (compact) Modifier.fillMaxHeight(0.88f) else Modifier.height(180.dp))
                    .background(ScoColors.NavyBorder.copy(alpha = 0.65f))
            )

            // RIGHT COLUMN: Active instrument's exchange clock + Exchange Index + vertical status & countdown
            ExchangeClockColumn(
                title = ExchangeSessionEngine.exchangeShortCity(profile),
                exchangeTag = profile.code,
                zdt = exchangeNow,
                dateFmt = dateFmt,
                status = sessionStatus,
                indexQuote = activeIndex,
                hmFontSp = hmFontSp,
                secFontSp = secFontSp,
                compact = compact,
                modifier = Modifier
                    .weight(1f)
                    .then(if (compact) Modifier.fillMaxHeight() else Modifier)
            )
        }
    }
}

@Composable
private fun ExchangeClockColumn(
    title: String,
    exchangeTag: String,
    zdt: ZonedDateTime,
    dateFmt: DateTimeFormatter,
    status: SessionStatus,
    indexQuote: ExchangeIndexQuote?,
    hmFontSp: androidx.compose.ui.unit.TextUnit,
    secFontSp: androidx.compose.ui.unit.TextUnit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val hmText = remember(zdt.hour, zdt.minute) {
        String.format(Locale.US, "%02d:%02d", zdt.hour, zdt.minute)
    }
    val secText = remember(zdt.second) {
        String.format(Locale.US, "%02d", zdt.second)
    }
    val (toneColor, toneBg) = when (status.tone) {
        SessionTone.OPEN -> ScoColors.Gain to ScoColors.GainBg
        SessionTone.EXTENDED -> ScoColors.Extended to ScoColors.ExtendedBg
        SessionTone.OVERNIGHT -> ScoColors.TealLight to ScoColors.TealDark
        SessionTone.CLOSED -> ScoColors.Loss to ScoColors.LossBg
    }

    val transitionKind = status.transitionKind
    val transitionSec = status.transitionSecondsLeft
    val isTransitionActive = transitionKind != null && transitionSec > 0
    val flashAnim = remember { Animatable(0f) }
    val popAnim = remember { Animatable(1f) }
    LaunchedEffect(transitionKind, transitionSec) {
        if (transitionKind != null && transitionSec > 0) {
            flashAnim.snapTo(1f)
            popAnim.snapTo(1.16f)
            launch {
                popAnim.animateTo(1f, animationSpec = tween(durationMillis = 280))
            }
            flashAnim.animateTo(0.14f, animationSpec = tween(durationMillis = 820))
        } else {
            flashAnim.snapTo(0f)
            popAnim.snapTo(1f)
        }
    }

    val colShape = RoundedCornerShape(if (compact) 11.dp else 14.dp)
    Box(
        modifier = modifier.clip(colShape)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (compact) Arrangement.SpaceBetween else Arrangement.spacedBy(4.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.height(if (compact) 18.dp else 19.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = ScoColors.TealLight,
                        fontSize = if (compact) 13.sp else 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                        lineHeight = 15.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Enlarged HH:mm + compact bottom-aligned :ss
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = hmText,
                        color = ScoColors.Cream,
                        fontSize = hmFontSp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = if (compact) (-2.3).sp else (-2.9).sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = ":$secText",
                        color = ScoColors.CreamSoft.copy(alpha = 0.9f),
                        fontSize = secFontSp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = if (compact) 5.dp else 4.dp, start = 1.dp)
                    )
                }
                Text(
                    text = zdt.format(dateFmt),
                    color = ScoColors.CreamSoft.copy(alpha = 0.9f),
                    fontSize = if (compact) 13.5.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 15.sp,
                    maxLines = 1
                )
                // Reserved slot keeps BOTH left & right index boxes aligned horizontally even when one side is US
                val isUsClock = remember(zdt.zone) {
                    zdt.zone.id in setOf(
                        "America/New_York",
                        "America/Chicago",
                        "America/Denver",
                        "America/Los_Angeles"
                    )
                }
                val us12hText = if (isUsClock) {
                    remember(zdt.hour, zdt.minute, zdt.zone) {
                        zdt.format(DateTimeFormatter.ofPattern("h:mm a z", Locale.US))
                    }
                } else " "
                Text(
                    text = us12hText,
                    color = if (isUsClock) ScoColors.TealLight else Color.Transparent,
                    fontSize = if (compact) 13.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 14.5.sp,
                    maxLines = 1
                )
                // Large, bold, responsive 3-line exchange benchmark index (persists EOD value when closed)
                if (indexQuote != null) {
                    val idxUp = indexQuote.changePct >= 0.0
                    val idxColor = if (idxUp) ScoColors.Gain else ScoColors.Loss
                    val valStr = Formatters.formatIndexValue(indexQuote.value)
                    val pctStr = Formatters.formatSignedPct(indexQuote.changePct)
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp, start = 3.dp, end = 3.dp)
                            .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                            .background(ScoColors.NavyDeep.copy(alpha = 0.65f))
                            .border(1.dp, idxColor.copy(alpha = 0.48f), RoundedCornerShape(if (compact) 10.dp else 12.dp))
                            .padding(horizontal = 5.dp, vertical = if (compact) 4.dp else 6.dp)
                    ) {
                        val valSp = (maxWidth.value * 0.185f).coerceIn(22f, 32f).sp
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = indexQuote.label,
                                color = ScoColors.TealLight,
                                fontSize = if (compact) 13.5.sp else 14.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                lineHeight = 14.sp,
                                maxLines = 1
                            )
                            Text(
                                text = valStr,
                                color = idxColor,
                                fontSize = valSp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = (-1.4).sp,
                                lineHeight = (valSp.value + 1f).sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = pctStr,
                                color = idxColor,
                                fontSize = if (compact) 15.5.sp else 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 17.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Compact halved status pill + 2× larger responsive session countdown box
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(toneBg)
                        .border(0.8.dp, toneColor.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(toneColor)
                        )
                        Text(
                            text = "$exchangeTag • ${status.phaseLabel}",
                            color = toneColor,
                            fontSize = if (compact) 10.5.sp else 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ScoColors.NavyDeep.copy(alpha = 0.92f))
                        .border(1.dp, ScoColors.Teal.copy(alpha = 0.48f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 3.dp)
                ) {
                    val cdSp = (maxWidth.value * 0.172f).coerceIn(20f, 30f).sp
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = status.countdownText,
                            color = ScoColors.Cream,
                            fontSize = cdSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-1.6).sp,
                            lineHeight = (cdSp.value + 1f).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = status.detailText,
                            color = ScoColors.CreamSoft.copy(alpha = 0.9f),
                            fontSize = if (compact) 9.5.sp else 10.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Full-column 10s open/close bell flash + semi-transparent centered countdown overlay
        if (isTransitionActive) {
            val isStart = transitionKind == SessionTransitionKind.START
            val accentColor = if (isStart) Color(0xFF00E676) else Color(0xFFFF9100)
            val labelColor = if (isStart) Color(0xFFB9F6CA) else Color(0xFFFFD180)
            val bellTitle = if (isStart) "START" else "CLOSE"
            val flash = flashAnim.value

            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.10f + 0.34f * flash),
                                accentColor.copy(alpha = 0.05f + 0.22f * flash),
                                accentColor.copy(alpha = 0.10f + 0.32f * flash)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        color = accentColor.copy(alpha = 0.42f + 0.56f * flash),
                        shape = colShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                val digitSp = (maxWidth.value * 0.40f).coerceIn(58f, 88f).sp
                val labelSp = (maxWidth.value * 0.095f).coerceIn(13f, 18f).sp
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .graphicsLayer {
                            val s = popAnim.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ScoColors.NavyDeep.copy(alpha = 0.54f),
                                    accentColor.copy(alpha = 0.14f + 0.18f * flash),
                                    ScoColors.NavyDeep.copy(alpha = 0.58f)
                                )
                            )
                        )
                        .border(
                            width = 1.6.dp,
                            color = accentColor.copy(alpha = 0.58f + 0.38f * flash),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = if (compact) 12.dp else 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = bellTitle,
                            color = labelColor.copy(alpha = 0.94f),
                            fontSize = labelSp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.6.sp,
                            maxLines = 1,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = accentColor.copy(alpha = 0.75f),
                                    blurRadius = 14f
                                )
                            )
                        )
                        Text(
                            text = transitionSec.toString(),
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = digitSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-2).sp,
                            lineHeight = (digitSp.value + 2f).sp,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = accentColor.copy(alpha = 0.85f),
                                    blurRadius = 26f
                                )
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroInstrumentCard(
    item: WatchlistItem,
    quote: InstrumentQuote?,
    options: OptionsSnapshot?,
    sessionStatus: SessionStatus,
    chartMode: ChartMode,
    candles: List<OhlcCandle>,
    timeframe: CandleTimeframe,
    nowMillis: Long,
    autoCyclePaused: Boolean,
    compact: Boolean,
    onNextItem: () -> Unit,
    onPrevItem: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleChartMode: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUp = (quote?.changePct ?: 0.0) >= 0.0
    val changeColor = if (quote == null) ScoColors.CreamMuted else if (isUp) ScoColors.Gain else ScoColors.Loss
    val changeBg = if (quote == null) ScoColors.Navy else if (isUp) ScoColors.GainBg else ScoColors.LossBg
    val currency = quote?.currency ?: if (item.exchangeLabel in listOf("XETR", "XFRA")) "EUR" else "USD"

    // Full-card green/red flash on live price tick rise/drop
    val flashAlpha = remember(item.id) { Animatable(0f) }
    var flashColor by remember(item.id) { mutableStateOf(ScoColors.Gain) }
    var prevTickPrice by remember(item.id) { mutableStateOf<Double?>(null) }
    LaunchedEffect(item.id, quote?.currentPrice) {
        val price = quote?.currentPrice ?: return@LaunchedEffect
        val prev = prevTickPrice
        prevTickPrice = price
        if (prev != null && abs(price - prev) > 1e-6) {
            flashColor = if (price > prev) ScoColors.Gain else ScoColors.Loss
            flashAlpha.snapTo(0.42f)
            flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 850))
        }
    }

    val tsLabel = remember(quote?.quoteTimestampMillis, item.id) {
        val ms = quote?.quoteTimestampMillis ?: 0L
        if (ms <= 0L) "No data"
        else {
            val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
            zdt.format(DateTimeFormatter.ofPattern("dd.MM HH:mm:ss", Locale.US))
        }
    }

    // Thick white border when held/paused via center 33% chart tap; flashes green/red on tick!
    val baseBorderColor = if (autoCyclePaused) Color.White else ScoColors.Teal.copy(alpha = 0.65f)
    val cardBorderColor = if (flashAlpha.value > 0.05f) flashColor else baseBorderColor
    val cardBorderWidth = if (autoCyclePaused || flashAlpha.value > 0.05f) 3.dp else 1.5.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 18.dp else 22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ScoColors.Navy, ScoColors.NavyCard)
                )
            )
            // Whole-card green/red flash overlay
            .background(flashColor.copy(alpha = flashAlpha.value))
            .border(cardBorderWidth, cardBorderColor, RoundedCornerShape(if (compact) 18.dp else 22.dp))
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)
    ) {
        // Enlarged Row 1: TICKER (left) | Full Name + Change Pill (center) | PRICE (right)
        // Row 2 removed completely — exchange/source/PRE-MARKET badges moved to the top of the chart!
        val heroName = quote?.name?.ifBlank { item.displayName } ?: item.displayName
        val currencyPrefix = Formatters.currencyPrefix(currency)
        val priceNumberText = if (quote != null) Formatters.formatPriceCompact(quote.currentPrice, currency) else "Loading…"
        val changePctText = if (quote != null) {
            (if (isUp) "▲ " else "▼ ") + Formatters.formatSignedPct(quote.changePct)
        } else "—"
        val changeAbsText = if (quote != null) {
            val sign = if (isUp) "+" else "−"
            val absStr = if (abs(quote.changeAbs) > 0.0 && abs(quote.changeAbs) < 0.05) {
                String.format(Locale.US, "%.4f", abs(quote.changeAbs))
            } else {
                String.format(Locale.US, "%.2f", abs(quote.changeAbs))
            }
            "$sign${Formatters.currencyPrefix(currency)}\u00A0$absStr"
        } else ""

        // Tight-padding responsive Hero Row 1 filling available width:
        // Landscape (compact): single 3-column strip (untouched!)
        // Portrait (!compact): spacious 2-row layout for HUGE price, bigger ticker & full-width name
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.weight(0.35f) else Modifier.padding(vertical = 2.dp)),
            contentAlignment = Alignment.Center
        ) {
            val priceScale = when {
                quote == null -> 0.088f
                priceNumberText.length >= 8 -> 0.096f
                priceNumberText.length >= 6 -> 0.106f
                else -> 0.124f
            }
            val priceFontSp = if (compact) {
                (maxWidth.value * priceScale).coerceIn(34f, 64f).sp
            } else {
                val pScale = when {
                    quote == null -> 0.115f
                    priceNumberText.length >= 8 -> 0.155f
                    priceNumberText.length >= 6 -> 0.188f
                    else -> 0.212f
                }
                (maxWidth.value * pScale).coerceIn(52f, 78f).sp
            }
            val currencyScale = if (currencyPrefix.length == 1) 0.78f else 0.50f
            val currencyFontSp = (priceFontSp.value * currencyScale).coerceIn(20f, 58f).sp
            val priceColor = when {
                flashAlpha.value > 0.08f -> flashColor
                quote == null -> ScoColors.Cream
                isUp -> ScoColors.Gain
                else -> ScoColors.Loss
            }
            val tickerScale = if (item.symbol.length >= 6) 0.074f else 0.092f
            val tickerFontSp = if (compact) {
                (maxWidth.value * tickerScale).coerceIn(25f, 46f).sp
            } else {
                if (item.symbol.length >= 6) 44.sp else 50.sp
            }
            val pctFontSp = if (compact) (maxWidth.value * 0.032f).coerceIn(12f, 17f).sp else 21.sp

            if (compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.symbol,
                        color = ScoColors.Cream,
                        fontSize = tickerFontSp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = (-2.0).sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Center column: instrument name above HORIZONTAL green/red change pill
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = heroName,
                            color = ScoColors.CreamSoft,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(changeBg)
                                .border(1.dp, changeColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 5.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = changePctText,
                                color = changeColor,
                                fontSize = pctFontSp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = (-0.5).sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (changeAbsText.isNotEmpty()) {
                                Text(
                                    text = "($changeAbsText)",
                                    color = changeColor.copy(alpha = 0.94f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = (-0.6).sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Snug currency symbol right against the enlarged price digits
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (quote != null) {
                            Text(
                                text = currencyPrefix,
                                color = priceColor.copy(alpha = 0.92f),
                                fontSize = currencyFontSp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = (-1.6).sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(bottom = 4.dp, end = 0.dp)
                            )
                        }
                        Text(
                            text = priceNumberText,
                            color = priceColor,
                            fontSize = priceFontSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-2.8).sp,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.End
                        )
                    }
                }
            } else {
                // Portrait 3-row Hero header: +50% bigger ticker, monumental price & +50% change pill
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.symbol,
                            color = ScoColors.Cream,
                            fontSize = tickerFontSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-2.0).sp,
                            lineHeight = (tickerFontSp.value + 1f).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = heroName,
                            color = ScoColors.CreamSoft,
                            fontSize = 18.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 21.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 5.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (quote != null) {
                            Text(
                                text = currencyPrefix,
                                color = priceColor.copy(alpha = 0.92f),
                                fontSize = currencyFontSp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = (-2.0).sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(bottom = 7.dp, end = 0.dp)
                            )
                        }
                        Text(
                            text = priceNumberText,
                            color = priceColor,
                            fontSize = priceFontSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-3.4).sp,
                            lineHeight = (priceFontSp.value + 2f).sp,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(changeBg)
                            .border(1.2.dp, changeColor.copy(alpha = 0.72f), RoundedCornerShape(11.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = changePctText,
                            color = changeColor,
                            fontSize = pctFontSp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = (-0.6).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (changeAbsText.isNotEmpty()) {
                            Text(
                                text = "($changeAbsText)",
                                color = changeColor.copy(alpha = 0.94f),
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = (-0.6).sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Row 3: slightly tighter & bigger PREV CLOSE | VOLUME (+ Data button) | Dominant PUT/CALL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(0.76f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ScoColors.NavyDeep.copy(alpha = 0.85f))
                    .border(1.dp, ScoColors.NavyBorder.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 5.dp)
            ) {
                Text(
                    text = "PREV CLOSE",
                    color = ScoColors.TealLight,
                    fontSize = if (compact) 8.5.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    lineHeight = 9.5.sp,
                    maxLines = 1
                )
                Text(
                    text = quote?.let { Formatters.formatPrice(it.prevClose, currency) } ?: "—",
                    color = ScoColors.CreamSoft,
                    fontSize = if (compact) 16.5.sp else 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 18.sp,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .weight(1.12f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ScoColors.IndigoSoft, ScoColors.CoastGuard)
                        )
                    )
                    .border(1.dp, ScoColors.TealLight.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VOLUME",
                        color = ScoColors.CreamSoft,
                        fontSize = if (compact) 8.5.sp else 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        lineHeight = 9.5.sp
                    )
                    Text(
                        text = quote?.let { Formatters.formatVolumeShort(it.volume) } ?: "—",
                        color = ScoColors.Cream,
                        fontSize = if (compact) 15.5.sp else 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 17.sp,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(ScoColors.NavyDeep.copy(alpha = 0.78f))
                        .border(1.dp, ScoColors.Cream.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                        .clickable { onOpenHistory() }
                        .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 5.dp)
                ) {
                    Text(
                        text = "Data",
                        color = ScoColors.Cream,
                        fontSize = if (compact) 11.sp else 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp
                    )
                }
            }

            // Dominant PUT / CALL (Deutsche Börse / Onvista Hebel or Yahoo US Options)
            OptionsDominanceCard(
                options = options,
                compact = compact,
                modifier = Modifier.weight(1.12f)
            )
        }

        // Row 4: Live Full-Day Intraday Price Chart (~15% shorter to feed enlarged Hero strip)
        val chartZoneId = remember(item.id, item.exchangeLabel) {
            ExchangeSessionEngine.resolveProfile(item).zoneId
        }
        val sourceBadge = if ((quote?.source ?: item.dataSource) == DataSourceType.DEUTSCHE_BOERSE) "DB" else "Y!"
        val extBadge = if (quote?.isExtendedSession == true && quote.sessionTag.isNotBlank()) quote.sessionTag else null
        IntradayPriceChart(
            quote = quote,
            currency = currency,
            exchangeZoneId = chartZoneId,
            exchangeBadge = item.exchangeLabel,
            sourceBadge = sourceBadge,
            sessionBadge = extBadge,
            chartMode = chartMode,
            candles = candles,
            timeframe = timeframe,
            isTradingActive = sessionStatus.isTradingActive,
            nowMillis = nowMillis,
            isUp = isUp,
            autoCyclePaused = autoCyclePaused,
            lastTradeLabel = tsLabel,
            fallbackPhaseLabel = sessionStatus.phaseLabel,
            onNextItem = onNextItem,
            onPrevItem = onPrevItem,
            onToggleHold = onToggleHold,
            onToggleChartMode = onToggleChartMode,
            modifier = if (compact) {
                Modifier
                    .fillMaxWidth()
                    .weight(0.65f)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            }
        )
    }
}

@Composable
private fun OptionsDominanceCard(
    options: OptionsSnapshot?,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val domColor = when (options?.dominantSide) {
        "CALL" -> ScoColors.Gain
        "PUT" -> ScoColors.Loss
        else -> ScoColors.CreamMuted
    }
    val headerText = if (options == null) {
        "PUT / CALL"
    } else {
        val expShort = options.nearestExpiry.removePrefix("20").replace("-", "/").ifBlank { "NEAR" }
        val kindTag = if (options.sourceLabel == "DB/ONV") "HEBEL" else options.metricUnit
        "$kindTag • $expShort"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(ScoColors.NavyDeep.copy(alpha = 0.9f))
            .border(1.dp, domColor.copy(alpha = if (options != null) 0.65f else 0.35f), RoundedCornerShape(9.dp))
            .padding(horizontal = 7.dp, vertical = if (compact) 4.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.5.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = headerText,
                color = ScoColors.TealLight,
                fontSize = if (compact) 8.sp else 8.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (options != null) {
                val pct = if (options.dominantSide == "PUT") (100.0 - options.callSharePct) else options.callSharePct
                Text(
                    text = "${options.dominantSide} ${pct.toInt()}%",
                    color = domColor,
                    fontSize = if (compact) 9.sp else 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 10.sp,
                    maxLines = 1
                )
            }
        }
        if (options != null) {
            // Mini Call (green) vs Put (red) bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 5.dp else 5.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(ScoColors.Loss.copy(alpha = 0.85f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((options.callSharePct.toFloat() / 100f).coerceIn(0.05f, 0.95f))
                        .background(ScoColors.Gain)
                )
            }
            val cStr = Formatters.formatVolumeShort(options.callCountOrVol)
            val pStr = Formatters.formatVolumeShort(options.putCountOrVol)
            val extra = when {
                options.dominantSide == "CALL" && options.topCallStrike != null -> {
                    val lev = options.topCallLeverage?.let { " ${String.format(Locale.US, "%.0fx", it)}" } ?: ""
                    "C${options.topCallStrike.toInt()}$lev"
                }
                options.dominantSide == "PUT" && options.topPutStrike != null -> {
                    val lev = options.topPutLeverage?.let { " ${String.format(Locale.US, "%.0fx", it)}" } ?: ""
                    "P${options.topPutStrike.toInt()}$lev"
                }
                else -> ""
            }
            Text(
                text = "C:$cStr P:$pStr $extra".trim(),
                color = ScoColors.CreamSoft,
                fontSize = if (compact) 8.5.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                lineHeight = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "N/A",
                color = ScoColors.CreamMuted,
                fontSize = if (compact) 13.sp else 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                lineHeight = 14.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IntradayPriceChart(
    quote: InstrumentQuote?,
    currency: String,
    exchangeZoneId: String,
    exchangeBadge: String,
    sourceBadge: String,
    sessionBadge: String?,
    chartMode: ChartMode,
    candles: List<OhlcCandle>,
    timeframe: CandleTimeframe,
    isTradingActive: Boolean,
    nowMillis: Long,
    isUp: Boolean,
    autoCyclePaused: Boolean,
    lastTradeLabel: String,
    fallbackPhaseLabel: String,
    onNextItem: () -> Unit,
    onPrevItem: () -> Unit,
    onToggleHold: () -> Unit,
    onToggleChartMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = if (quote == null) ScoColors.TealLight else if (isUp) ScoColors.Gain else ScoColors.Loss
    val latestOnNext by rememberUpdatedState(onNextItem)
    val latestOnPrev by rememberUpdatedState(onPrevItem)
    val latestOnToggleHold by rememberUpdatedState(onToggleHold)
    val latestOnToggleChartMode by rememberUpdatedState(onToggleChartMode)
    val textMeasurer = rememberTextMeasurer()

    // Brief visual 4-zone highlight overlay when tapping the chart:
    // 0 = left (NEXT), 1 = center-top (LINE/CANDLES), 2 = right (PREV), 3 = center-bottom (HOLD/AUTO)
    var activeTouchZone by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(activeTouchZone) {
        if (activeTouchZone != null) {
            delay(1300L)
            activeTouchZone = null
        }
    }

    val exZone = remember(exchangeZoneId) {
        runCatching { ZoneId.of(exchangeZoneId) }.getOrDefault(ZoneId.of("UTC"))
    }
    val hhmmFmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.US) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd.MM", Locale.US) }

    val timedPoints = remember(quote?.id, quote?.intradayPoints, quote?.dayWindowStartSec, quote?.dayWindowEndSec) {
        val pts = quote?.intradayPoints.orEmpty().filter { it.epochSec > 0L && it.price > 0.0 }
        if (pts.size >= 2 && quote != null && quote.dayWindowEndSec > quote.dayWindowStartSec) pts else emptyList()
    }
    val winStart = quote?.dayWindowStartSec ?: 0L
    val winEnd = quote?.dayWindowEndSec ?: 0L
    val regStart = quote?.regularStartSec ?: 0L
    val regEnd = quote?.regularEndSec ?: 0L
    val hasExtendedHours = timedPoints.isNotEmpty() && regStart > 0L && regEnd > regStart &&
        (winStart < regStart - 60L || winEnd > regEnd + 60L)

    val points = remember(quote?.id, timedPoints, quote?.intradaySeries, quote?.currentPrice, quote?.prevClose, quote?.dayLow, quote?.dayHigh) {
        when {
            quote == null -> emptyList()
            timedPoints.size >= 2 -> timedPoints.map { it.price }
            quote.intradaySeries.size >= 2 -> quote.intradaySeries
            else -> buildList {
                if (quote.prevClose > 0.0) add(quote.prevClose)
                if (quote.dayLow > 0.0) add(quote.dayLow)
                if (quote.dayHigh > 0.0) add(quote.dayHigh)
                if (quote.currentPrice > 0.0) add(quote.currentPrice)
            }.let { if (it.size >= 2) it else if (quote.currentPrice > 0.0) listOf(quote.currentPrice, quote.currentPrice) else emptyList() }
        }
    }

    // Live-merged candlestick series capped strictly at <= 10 zoomed candles synced to selected timeframe
    val displayCandles = remember(candles, quote?.currentPrice, timeframe, nowMillis / 1000L, isTradingActive, exZone) {
        val base = candles.takeLast(10)
        val liveP = quote?.currentPrice ?: 0.0
        if (base.isEmpty() || liveP <= 0.0 || !isTradingActive) {
            base
        } else {
            val last = base.last()
            val tfSec = timeframe.minutes.toLong() * 60L
            val nowSec = nowMillis / 1000L
            val isNewBucket = if (timeframe == CandleTimeframe.D1) {
                Instant.ofEpochSecond(nowSec).atZone(exZone).toLocalDate() >
                    Instant.ofEpochSecond(last.epochSec).atZone(exZone).toLocalDate()
            } else {
                nowSec >= last.epochSec + tfSec && nowSec < last.epochSec + tfSec * 3L
            }
            if (isNewBucket) {
                val bucketStart = if (timeframe == CandleTimeframe.D1) {
                    nowSec
                } else {
                    last.epochSec + ((nowSec - last.epochSec) / tfSec) * tfSec
                }
                (base + OhlcCandle(
                    epochSec = bucketStart,
                    open = last.close,
                    high = maxOf(last.close, liveP),
                    low = minOf(last.close, liveP),
                    close = liveP
                )).takeLast(10)
            } else {
                base.dropLast(1) + OhlcCandle(
                    epochSec = last.epochSec,
                    open = last.open,
                    high = maxOf(last.high, liveP),
                    low = minOf(last.low, liveP),
                    close = liveP,
                    volume = last.volume
                )
            }
        }
    }

    val isCandleMode = chartMode == ChartMode.CANDLES
    val refClose = quote?.prevClose?.takeIf { it > 0.0 } ?: points.firstOrNull() ?: 0.0
    val livePrice = if (isCandleMode && displayCandles.isNotEmpty()) {
        quote?.currentPrice?.takeIf { it > 0.0 } ?: displayCandles.last().close
    } else {
        quote?.currentPrice?.takeIf { it > 0.0 } ?: points.lastOrNull() ?: 0.0
    }
    val displayMin = remember(isCandleMode, displayCandles, quote?.dayLow, points) {
        if (isCandleMode) {
            displayCandles.minOfOrNull { it.low } ?: 0.0
        } else {
            val seriesMin = points.minOrNull() ?: 0.0
            if (quote != null && quote.dayLow > 0.0 && (seriesMin <= 0.0 || quote.dayLow < seriesMin)) quote.dayLow else seriesMin
        }
    }
    val displayMax = remember(isCandleMode, displayCandles, quote?.dayHigh, points) {
        if (isCandleMode) {
            displayCandles.maxOfOrNull { it.high } ?: 0.0
        } else {
            val seriesMax = points.maxOrNull() ?: 0.0
            if (quote != null && quote.dayHigh > 0.0 && quote.dayHigh > seriesMax) quote.dayHigh else seriesMax
        }
    }

    val axisText = remember(isCandleMode, displayCandles, timeframe, timedPoints, winStart, winEnd, regStart, regEnd, exZone) {
        if (isCandleMode) {
            if (displayCandles.isEmpty()) ""
            else {
                val fmt = if (timeframe == CandleTimeframe.D1) dayFmt else hhmmFmt
                val firstStr = Instant.ofEpochSecond(displayCandles.first().epochSec).atZone(exZone).format(fmt)
                val lastStr = Instant.ofEpochSecond(displayCandles.last().epochSec).atZone(exZone).format(fmt)
                if (displayCandles.size >= 3) {
                    val midStr = Instant.ofEpochSecond(displayCandles[displayCandles.size / 2].epochSec).atZone(exZone).format(fmt)
                    "$firstStr  │  $midStr  │  $lastStr"
                } else {
                    "$firstStr — $lastStr"
                }
            }
        } else if (timedPoints.isEmpty() || winEnd <= winStart) {
            ""
        } else {
            val s = Instant.ofEpochSecond(winStart).atZone(exZone).format(hhmmFmt)
            val e = Instant.ofEpochSecond(winEnd).atZone(exZone).format(hhmmFmt)
            if (hasExtendedHours) {
                val rS = Instant.ofEpochSecond(regStart).atZone(exZone).format(hhmmFmt)
                val rE = Instant.ofEpochSecond(regEnd).atZone(exZone).format(hhmmFmt)
                "$s  │  $rS–$rE  │  $e"
            } else {
                "$s — $e"
            }
        }
    }

    val refLabelStyle = remember {
        TextStyle(
            color = ScoColors.CreamSoft,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
    val liveLabelStyle = remember {
        TextStyle(
            color = ScoColors.Cream,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
    }
    val refBadgeText = remember(refClose, currency) {
        if (refClose > 0.0) "PREV ${Formatters.formatPriceCompact(refClose, currency)}" else ""
    }
    val liveBadgeText = remember(livePrice, currency) {
        if (livePrice > 0.0) Formatters.formatPriceCompact(livePrice, currency) else ""
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(ScoColors.NavyDarkest.copy(alpha = 0.85f))
            .border(1.dp, ScoColors.NavyBorder.copy(alpha = 0.55f), RoundedCornerShape(11.dp))
            // 4-zone gesture EXCLUSIVELY on the chart:
            // Left 33% -> Next | Center 33% TOP 50% -> LINE/CANDLES | Center 33% BOTTOM 50% -> HOLD/AUTO | Right 33% -> Prev
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val third = size.width / 3f
                    when {
                        offset.x < third -> {
                            activeTouchZone = 0
                            latestOnNext()
                        }
                        offset.x > third * 2f -> {
                            activeTouchZone = 2
                            latestOnPrev()
                        }
                        offset.y < size.height / 2f -> {
                            activeTouchZone = 1
                            latestOnToggleChartMode()
                        }
                        else -> {
                            activeTouchZone = 3
                            latestOnToggleHold()
                        }
                    }
                }
            }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (isCandleMode) {
            if (displayCandles.isNotEmpty()) {
                val volLabelStyle = remember {
                    TextStyle(
                        color = ScoColors.CreamSoft,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                val volLiveLabelStyle = remember {
                    TextStyle(
                        color = ScoColors.Cream,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                val volTagStyle = remember {
                    TextStyle(
                        color = ScoColors.TealLight.copy(alpha = 0.85f),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 13.dp, bottom = 14.dp)
                ) {
                    val minVal = displayCandles.minOf { it.low }
                    val maxVal = displayCandles.maxOf { it.high }
                    val rawSpan = maxVal - minVal
                    val span = if (rawSpan < 1e-6) maxOf(maxVal * 0.004, 0.01) else rawSpan
                    val pad = span * 0.14
                    val yMin = minVal - pad
                    val yMax = maxVal + pad
                    val yRange = (yMax - yMin).coerceAtLeast(1e-6)

                    val liveMeasure = if (liveBadgeText.isNotEmpty()) {
                        textMeasurer.measure(liveBadgeText, style = liveLabelStyle)
                    } else null
                    val badgePadH = 4.dp.toPx()
                    val badgePadV = 1.5.dp.toPx()
                    val rightReserve = if (liveMeasure != null) liveMeasure.size.width + badgePadH * 2 + 6.dp.toPx() else 6.dp.toPx()
                    val plotStartX = 2.dp.toPx()
                    val plotWidth = (size.width - plotStartX - rightReserve).coerceAtLeast(24f)

                    val maxVol = displayCandles.maxOfOrNull { it.volume } ?: 0L
                    val hasVol = maxVol > 0L
                    val priceBottom = if (hasVol) size.height * 0.70f else size.height
                    val volTop = size.height * 0.77f
                    val volMaxH = (size.height - volTop).coerceAtLeast(8f)

                    fun yFor(value: Double): Float = priceBottom - (((value - yMin) / yRange).toFloat() * priceBottom)

                    // Subtle grid lines in price panel
                    val gridColor = ScoColors.NavyBorder.copy(alpha = 0.25f)
                    for (g in 1..2) {
                        val gy = priceBottom * (g / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(plotStartX, gy),
                            end = Offset(plotStartX + plotWidth, gy),
                            strokeWidth = 0.6.dp.toPx()
                        )
                    }

                    // Divider between price candles and volume histogram
                    if (hasVol) {
                        drawLine(
                            color = ScoColors.NavyBorder.copy(alpha = 0.55f),
                            start = Offset(plotStartX, size.height * 0.73f),
                            end = Offset(plotStartX + plotWidth, size.height * 0.73f),
                            strokeWidth = 0.7.dp.toPx()
                        )
                        val vTag = textMeasurer.measure("VOL", style = volTagStyle)
                        drawText(
                            textLayoutResult = vTag,
                            topLeft = Offset(
                                plotStartX + plotWidth + 5.dp.toPx(),
                                (volTop + volMaxH / 2f - vTag.size.height / 2f).coerceIn(0f, (size.height - vTag.size.height).coerceAtLeast(0f))
                            )
                        )
                    }

                    // Show PREV close dashed line when it falls inside zoomed candle range
                    if (refClose > 0.0 && refClose in yMin..yMax) {
                        val ry = yFor(refClose)
                        drawLine(
                            color = ScoColors.CreamMuted.copy(alpha = 0.45f),
                            start = Offset(plotStartX, ry),
                            end = Offset(plotStartX + plotWidth, ry),
                            strokeWidth = 0.9.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        )
                    }

                    val slotCount = maxOf(displayCandles.size, 5)
                    val slotW = plotWidth / slotCount.toFloat()
                    val startOffset = (slotCount - displayCandles.size) * slotW
                    val bodyW = (slotW * 0.62f).coerceIn(5.dp.toPx(), 26.dp.toPx())
                    val wickW = 1.6.dp.toPx()
                    val minBodyH = 2.dp.toPx()

                    displayCandles.forEachIndexed { idx, c ->
                        val isLive = idx == displayCandles.lastIndex
                        val slotLeft = plotStartX + startOffset + idx * slotW
                        val cx = slotLeft + slotW / 2f

                        // Highlight lane for the live forming candle
                        if (isLive) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.07f),
                                topLeft = Offset(slotLeft + 1.dp.toPx(), 0f),
                                size = Size((slotW - 2.dp.toPx()).coerceAtLeast(1f), size.height),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }

                        val isBull = c.close >= c.open
                        val cColor = if (isBull) ScoColors.Gain else ScoColors.Loss
                        val yHigh = yFor(c.high).coerceIn(0f, priceBottom)
                        val yLow = yFor(c.low).coerceIn(0f, priceBottom)
                        val yOpen = yFor(c.open).coerceIn(0f, priceBottom)
                        val yClose = yFor(c.close).coerceIn(0f, priceBottom)

                        drawLine(
                            color = cColor.copy(alpha = if (isLive) 1f else 0.9f),
                            start = Offset(cx, yHigh),
                            end = Offset(cx, yLow),
                            strokeWidth = wickW,
                            cap = StrokeCap.Round
                        )

                        val top = minOf(yOpen, yClose)
                        val rawH = abs(yClose - yOpen)
                        val bodyH = maxOf(rawH, minBodyH)
                        val bodyTop = (if (rawH < minBodyH) (top - (minBodyH - rawH) / 2f) else top)
                            .coerceIn(0f, (priceBottom - bodyH).coerceAtLeast(0f))
                        val bodyLeft = cx - bodyW / 2f

                        drawRoundRect(
                            color = cColor.copy(alpha = if (isLive) 1f else 0.92f),
                            topLeft = Offset(bodyLeft, bodyTop),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        if (isLive) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.7f),
                                topLeft = Offset(bodyLeft, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }

                        // Per-candle volume bar + compact volume number right underneath each candle
                        if (hasVol) {
                            val vFrac = if (c.volume > 0L) (c.volume.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f) else 0f
                            val vBarH = if (c.volume > 0L) (vFrac * volMaxH).coerceAtLeast(2.dp.toPx()) else 0f
                            val vLeft = cx - bodyW / 2f
                            if (vBarH > 0f) {
                                drawRoundRect(
                                    color = cColor.copy(alpha = if (isLive) 0.78f else 0.56f),
                                    topLeft = Offset(vLeft, size.height - vBarH),
                                    size = Size(bodyW, vBarH),
                                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                                )
                                if (isLive) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.55f),
                                        topLeft = Offset(vLeft, size.height - vBarH),
                                        size = Size(bodyW, vBarH),
                                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                                        style = Stroke(width = 0.8.dp.toPx())
                                    )
                                }
                            }
                            val vStr = Formatters.formatVolumeCompact(c.volume)
                            if (vStr.isNotEmpty() && slotW >= 24.dp.toPx()) {
                                val vm = textMeasurer.measure(vStr, style = if (isLive) volLiveLabelStyle else volLabelStyle)
                                val vx = (cx - vm.size.width / 2f).coerceIn(slotLeft, (slotLeft + slotW - vm.size.width).coerceAtLeast(slotLeft))
                                val vy = (size.height * 0.74f).coerceIn(0f, (size.height - vm.size.height).coerceAtLeast(0f))
                                drawText(textLayoutResult = vm, topLeft = Offset(vx, vy))
                            }
                        }
                    }

                    val lastCandle = displayCandles.last()
                    val lastIsBull = lastCandle.close >= lastCandle.open
                    val liveColor = if (lastIsBull) ScoColors.Gain else ScoColors.Loss
                    val lastY = yFor(livePrice.takeIf { it > 0.0 } ?: lastCandle.close).coerceIn(0f, priceBottom)

                    // Dotted guide line aligned to live candle close + right-axis price pill
                    drawLine(
                        color = liveColor.copy(alpha = 0.65f),
                        start = Offset(plotStartX, lastY),
                        end = Offset(plotStartX + plotWidth + 3.dp.toPx(), lastY),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f), 0f)
                    )

                    if (liveMeasure != null) {
                        val bw = liveMeasure.size.width + badgePadH * 2
                        val bh = liveMeasure.size.height + badgePadV * 2
                        val bx = (size.width - bw).coerceAtLeast(0f)
                        val by = (lastY - bh / 2f).coerceIn(0f, (priceBottom - bh).coerceAtLeast(0f))
                        drawRoundRect(
                            color = liveColor.copy(alpha = 0.95f),
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawText(
                            textLayoutResult = liveMeasure,
                            topLeft = Offset(bx + badgePadH, by + badgePadV)
                        )
                    }
                }
            } else {
                Text(
                    text = "Loading ${timeframe.label} candles…",
                    color = ScoColors.CreamMuted,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        } else if (points.size >= 2) {
            val lineVolStyle = remember {
                TextStyle(
                    color = ScoColors.CreamSoft,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 13.dp, bottom = 14.dp)
            ) {
                val minVal = minOf(points.minOrNull() ?: 0.0, if (refClose > 0.0) refClose else Double.MAX_VALUE)
                val maxVal = maxOf(points.maxOrNull() ?: 1.0, if (refClose > 0.0) refClose else 0.0)
                val rawSpan = (maxVal - minVal)
                val span = if (rawSpan < 1e-6) maxOf(maxVal * 0.005, 0.01) else rawSpan
                val pad = span * 0.14
                val yMin = minVal - pad
                val yMax = maxVal + pad
                val yRange = (yMax - yMin).coerceAtLeast(1e-6)

                val liveMeasure = if (liveBadgeText.isNotEmpty()) {
                    textMeasurer.measure(liveBadgeText, style = liveLabelStyle)
                } else null
                val refMeasure = if (refBadgeText.isNotEmpty()) {
                    textMeasurer.measure(refBadgeText, style = refLabelStyle)
                } else null
                val badgePadH = 4.dp.toPx()
                val badgePadV = 1.5.dp.toPx()
                val rightReserve = if (liveMeasure != null) liveMeasure.size.width + badgePadH * 2 + 6.dp.toPx() else 6.dp.toPx()
                val plotStartX = 2.dp.toPx()
                val plotWidth = (size.width - plotStartX - rightReserve).coerceAtLeast(24f)
                val winSpan = (winEnd - winStart).coerceAtLeast(1L).toFloat()

                fun xForIdx(idx: Int): Float =
                    if (points.size <= 1) plotStartX + plotWidth
                    else plotStartX + (idx.toFloat() / (points.size - 1).toFloat()) * plotWidth

                fun xForSec(sec: Long): Float =
                    plotStartX + (((sec - winStart).toFloat() / winSpan).coerceIn(0f, 1f)) * plotWidth

                fun yFor(value: Double): Float = size.height - (((value - yMin) / yRange).toFloat() * size.height)

                // Shade outside-session zones (pre-market / after-hours / overnight) when timestamps exist
                if (timedPoints.isNotEmpty() && regStart > 0L && regEnd > regStart) {
                    val regLeft = xForSec(regStart)
                    val regRight = xForSec(regEnd)
                    val extShade = ScoColors.Extended.copy(alpha = 0.11f)
                    val extLine = ScoColors.Extended.copy(alpha = 0.45f)
                    if (regLeft > plotStartX + 2f) {
                        drawRect(
                            color = extShade,
                            topLeft = Offset(plotStartX, 0f),
                            size = Size(regLeft - plotStartX, size.height)
                        )
                        drawLine(
                            color = extLine,
                            start = Offset(regLeft, 0f),
                            end = Offset(regLeft, size.height),
                            strokeWidth = 0.9.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                        )
                    }
                    if (regRight < plotStartX + plotWidth - 2f) {
                        drawRect(
                            color = extShade,
                            topLeft = Offset(regRight, 0f),
                            size = Size((plotStartX + plotWidth) - regRight, size.height)
                        )
                        drawLine(
                            color = extLine,
                            start = Offset(regRight, 0f),
                            end = Offset(regRight, size.height),
                            strokeWidth = 0.9.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                        )
                    }
                }

                // Intraday volume histogram along bottom 28% with peak & latest bar volume numbers
                val maxVol = timedPoints.maxOfOrNull { it.volume } ?: 0L
                if (timedPoints.size >= 2 && maxVol > 0L) {
                    val volZoneH = size.height * 0.28f
                    val volCeilingY = size.height - volZoneH
                    val barW = (plotWidth / timedPoints.size.toFloat()).coerceIn(1.5.dp.toPx(), 6.dp.toPx())
                    var peakIdx = 0
                    var lastNonZeroIdx = -1
                    timedPoints.forEachIndexed { idx, pt ->
                        if (pt.volume > timedPoints[peakIdx].volume) peakIdx = idx
                        if (pt.volume > 0L) lastNonZeroIdx = idx
                        if (pt.volume > 0L) {
                            val isExt = regStart > 0L && regEnd > regStart && (pt.epochSec < regStart || pt.epochSec > regEnd)
                            val prevP = if (idx > 0) timedPoints[idx - 1].price else refClose
                            val barColor = when {
                                isExt -> ScoColors.Extended.copy(alpha = 0.34f)
                                pt.price >= prevP -> ScoColors.Gain.copy(alpha = 0.36f)
                                else -> ScoColors.Loss.copy(alpha = 0.36f)
                            }
                            val bh = ((pt.volume.toFloat() / maxVol.toFloat()) * volZoneH).coerceAtLeast(1.5.dp.toPx())
                            val bx = (xForSec(pt.epochSec) - barW / 2f).coerceIn(plotStartX, (plotStartX + plotWidth - barW).coerceAtLeast(plotStartX))
                            drawRect(
                                color = barColor,
                                topLeft = Offset(bx, size.height - bh),
                                size = Size(barW, bh)
                            )
                        }
                    }
                    // Subtle ceiling line for the volume zone
                    drawLine(
                        color = ScoColors.CreamMuted.copy(alpha = 0.22f),
                        start = Offset(plotStartX, volCeilingY),
                        end = Offset(plotStartX + plotWidth, volCeilingY),
                        strokeWidth = 0.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f), 0f)
                    )
                    // Draw peak bar volume pill right on the tallest spike
                    val peakTxt = "VOL ${Formatters.formatVolumeCompact(maxVol)}"
                    val pm = textMeasurer.measure(peakTxt, style = lineVolStyle)
                    val pxCenter = xForSec(timedPoints[peakIdx].epochSec)
                    val pbx = (pxCenter - pm.size.width / 2f - 2.dp.toPx())
                        .coerceIn(plotStartX, (plotStartX + plotWidth - pm.size.width - 4.dp.toPx()).coerceAtLeast(plotStartX))
                    val pby = (volCeilingY - pm.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                    drawRoundRect(
                        color = ScoColors.NavyDarkest.copy(alpha = 0.80f),
                        topLeft = Offset(pbx, pby),
                        size = Size(pm.size.width + 4.dp.toPx(), pm.size.height + 1.5.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawText(textLayoutResult = pm, topLeft = Offset(pbx + 2.dp.toPx(), pby + 0.75.dp.toPx()))

                    // Show latest non-zero bar volume pill if distinct from the peak spike
                    if (lastNonZeroIdx >= 0 && lastNonZeroIdx != peakIdx) {
                        val lv = timedPoints[lastNonZeroIdx].volume
                        val lTxt = "V ${Formatters.formatVolumeCompact(lv)}"
                        val lm = textMeasurer.measure(lTxt, style = lineVolStyle)
                        val lbx = (plotStartX + plotWidth - lm.size.width - 4.dp.toPx()).coerceAtLeast(plotStartX)
                        val lby = (size.height - lm.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                        if (lbx > pbx + pm.size.width + 8.dp.toPx() || lby > pby + pm.size.height + 4.dp.toPx()) {
                            drawRoundRect(
                                color = ScoColors.NavyDarkest.copy(alpha = 0.80f),
                                topLeft = Offset(lbx, lby),
                                size = Size(lm.size.width + 4.dp.toPx(), lm.size.height + 1.5.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                            drawText(textLayoutResult = lm, topLeft = Offset(lbx + 2.dp.toPx(), lby + 0.75.dp.toPx()))
                        }
                    }
                }

                // Previous close dashed reference line
                val refY = if (refClose > 0.0) yFor(refClose).coerceIn(0f, size.height) else -1f
                if (refY >= 0f) {
                    drawLine(
                        color = ScoColors.CreamMuted.copy(alpha = 0.55f),
                        start = Offset(plotStartX, refY),
                        end = Offset(plotStartX + plotWidth, refY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                val useTimed = timedPoints.size >= 2
                val fillPath = Path()
                val fullLinePath = Path()
                val lastIdx = if (useTimed) timedPoints.lastIndex else points.lastIndex
                for (idx in 0..lastIdx) {
                    val px = if (useTimed) xForSec(timedPoints[idx].epochSec) else xForIdx(idx)
                    val py = yFor(if (useTimed) timedPoints[idx].price else points[idx])
                    if (idx == 0) {
                        fullLinePath.moveTo(px, py)
                        fillPath.moveTo(px, size.height)
                        fillPath.lineTo(px, py)
                    } else {
                        fullLinePath.lineTo(px, py)
                        fillPath.lineTo(px, py)
                    }
                }
                val lastX = if (useTimed) xForSec(timedPoints.last().epochSec) else xForIdx(points.lastIndex)
                val lastY = yFor(if (useTimed) timedPoints.last().price else points.last()).coerceIn(0f, size.height)
                fillPath.lineTo(lastX, size.height)
                fillPath.close()

                // Strong dominant green (rising) / red (falling) fill under the line for clear visibility
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.54f), lineColor.copy(alpha = 0.12f))
                    )
                )

                if (useTimed && regStart > 0L && regEnd > regStart) {
                    val extColor = ScoColors.Extended.copy(alpha = 0.92f)
                    val extWidth = 1.8.dp.toPx()
                    val regWidth = 2.6.dp.toPx()
                    for (idx in 1 until timedPoints.size) {
                        val p0 = timedPoints[idx - 1]
                        val p1 = timedPoints[idx]
                        val isExtSeg = p0.epochSec < regStart || p1.epochSec > regEnd
                        drawLine(
                            color = if (isExtSeg) extColor else lineColor,
                            start = Offset(xForSec(p0.epochSec), yFor(p0.price)),
                            end = Offset(xForSec(p1.epochSec), yFor(p1.price)),
                            strokeWidth = if (isExtSeg) extWidth else regWidth,
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    drawPath(
                        path = fullLinePath,
                        color = lineColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                val lastIsExt = useTimed && regStart > 0L && regEnd > regStart &&
                    (timedPoints.last().epochSec < regStart || timedPoints.last().epochSec > regEnd)
                val dotColor = if (lastIsExt) ScoColors.Extended else lineColor

                // Dotted horizontal price guide line from live dot to right-axis live price pill
                drawLine(
                    color = dotColor.copy(alpha = 0.55f),
                    start = Offset(plotStartX, lastY),
                    end = Offset(plotStartX + plotWidth + 3.dp.toPx(), lastY),
                    strokeWidth = 0.9.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f), 0f)
                )

                drawCircle(
                    color = dotColor.copy(alpha = 0.35f),
                    radius = 5.5.dp.toPx(),
                    center = Offset(lastX, lastY)
                )
                drawCircle(
                    color = ScoColors.Cream,
                    radius = 2.8.dp.toPx(),
                    center = Offset(lastX, lastY)
                )

                // Draw PREV <close> pill right on the dashed reference line (left edge)
                if (refMeasure != null && refY >= 0f) {
                    val bw = refMeasure.size.width + badgePadH * 2
                    val bh = refMeasure.size.height + badgePadV * 2
                    val by = (refY - bh / 2f).coerceIn(0f, (size.height - bh).coerceAtLeast(0f))
                    drawRoundRect(
                        color = ScoColors.NavyDarkest.copy(alpha = 0.92f),
                        topLeft = Offset(plotStartX + 1.dp.toPx(), by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = ScoColors.CreamMuted.copy(alpha = 0.55f),
                        topLeft = Offset(plotStartX + 1.dp.toPx(), by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                    drawText(
                        textLayoutResult = refMeasure,
                        topLeft = Offset(plotStartX + 1.dp.toPx() + badgePadH, by + badgePadV)
                    )
                }

                // Draw live/close <price> pill right on the right axis aligned to the price line!
                if (liveMeasure != null) {
                    val bw = liveMeasure.size.width + badgePadH * 2
                    val bh = liveMeasure.size.height + badgePadV * 2
                    val bx = (size.width - bw).coerceAtLeast(0f)
                    val by = (lastY - bh / 2f).coerceIn(0f, (size.height - bh).coerceAtLeast(0f))
                    drawRoundRect(
                        color = dotColor.copy(alpha = 0.92f),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawText(
                        textLayoutResult = liveMeasure,
                        topLeft = Offset(bx + badgePadH, by + badgePadV)
                    )
                }
            }
        } else {
            Text(
                text = "Session chart • $fallbackPhaseLabel",
                color = ScoColors.CreamMuted,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (displayMax > 0.0) {
            Text(
                text = "HIGH ${Formatters.formatPriceCompact(displayMax, currency)}",
                color = ScoColors.CreamMuted,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
        // Moved exchange / Y! / DB / PRE-MARKET badges cleanly to the top center of the chart
        Row(
            modifier = Modifier.align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ScoColors.Indigo.copy(alpha = 0.9f))
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = exchangeBadge,
                    color = ScoColors.Cream,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ScoColors.TealDark.copy(alpha = 0.9f))
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = sourceBadge,
                    color = ScoColors.CreamSoft,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp
                )
            }
            if (!sessionBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ScoColors.ExtendedBg)
                        .border(0.8.dp, ScoColors.Extended.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = sessionBadge,
                        color = ScoColors.Extended,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 9.sp,
                        maxLines = 1
                    )
                }
            }
        }
        if (isCandleMode) {
            Text(
                text = "CANDLES ${timeframe.label} (${displayCandles.size})",
                color = Color(0xFFFFCC00),
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        } else if (quote != null && points.size >= 2) {
            Text(
                text = if (hasExtendedHours) "DAY 5m • EXT" else "DAY 5m",
                color = if (hasExtendedHours) ScoColors.Extended else ScoColors.TealLight.copy(alpha = 0.85f),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
        if (displayMin > 0.0) {
            Text(
                text = "LOW ${Formatters.formatPriceCompact(displayMin, currency)}",
                color = ScoColors.CreamMuted,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
        if (axisText.isNotEmpty()) {
            Text(
                text = axisText,
                color = ScoColors.CreamMuted.copy(alpha = 0.85f),
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        Text(
            text = lastTradeLabel,
            color = ScoColors.CreamSoft.copy(alpha = 0.8f),
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        // 4-zone highlight overlay shown cleanly when touching the chart
        AnimatedVisibility(
            visible = activeTouchZone != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(380)),
            modifier = Modifier.fillMaxSize()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left 33%: NEXT
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (activeTouchZone == 0) Color.White.copy(alpha = 0.22f)
                            else Color.Black.copy(alpha = 0.30f)
                        )
                        .border(
                            width = if (activeTouchZone == 0) 1.5.dp else 0.75.dp,
                            color = if (activeTouchZone == 0) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.3f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "‹ NEXT",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Center 33%: Split vertically — Top 50% switches LINE <-> CANDLES, Bottom 50% HOLD <-> AUTO
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(
                                if (activeTouchZone == 1) Color(0xFFFFCC00).copy(alpha = 0.30f)
                                else Color.Black.copy(alpha = 0.30f)
                            )
                            .border(
                                width = if (activeTouchZone == 1) 1.5.dp else 0.75.dp,
                                color = if (activeTouchZone == 1) Color(0xFFFFCC00) else Color.White.copy(alpha = 0.3f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isCandleMode) "CANDLES" else "LINE",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(
                                if (activeTouchZone == 3) Color.White.copy(alpha = 0.22f)
                                else Color.Black.copy(alpha = 0.30f)
                            )
                            .border(
                                width = if (activeTouchZone == 3) 1.5.dp else 0.75.dp,
                                color = if (activeTouchZone == 3) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.3f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                isCandleMode -> "🔒 LOCKED"
                                autoCyclePaused -> "⏸ HOLD"
                                else -> "▶ AUTO"
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Right 33%: PREV
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (activeTouchZone == 2) Color.White.copy(alpha = 0.22f)
                            else Color.Black.copy(alpha = 0.30f)
                        )
                        .border(
                            width = if (activeTouchZone == 2) 1.5.dp else 0.75.dp,
                            color = if (activeTouchZone == 2) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.3f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PREV ›",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

/**
 * Clean Windows-style taskbar speaker vector icon (crisp monochrome cone + sound waves / X mute).
 */
@Composable
private fun WindowsSpeakerIcon(
    enabled: Boolean,
    tint: Color = ScoColors.Cream,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val speaker = Path().apply {
            moveTo(w * 0.12f, h * 0.36f)
            lineTo(w * 0.32f, h * 0.36f)
            lineTo(w * 0.56f, h * 0.16f)
            lineTo(w * 0.56f, h * 0.84f)
            lineTo(w * 0.32f, h * 0.64f)
            lineTo(w * 0.12f, h * 0.64f)
            close()
        }
        drawPath(path = speaker, color = tint)

        val strokeW = (w * 0.095f).coerceAtLeast(1.4f)
        if (enabled) {
            // Inner wave arc
            drawArc(
                color = tint,
                startAngle = -48f,
                sweepAngle = 96f,
                useCenter = false,
                topLeft = Offset(w * 0.44f, h * 0.30f),
                size = Size(w * 0.30f, h * 0.40f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            // Outer wave arc
            drawArc(
                color = tint,
                startAngle = -52f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(w * 0.48f, h * 0.16f),
                size = Size(w * 0.44f, h * 0.68f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        } else {
            // Crisp Windows mute "X"
            val xColor = ScoColors.Loss
            drawLine(
                color = xColor,
                start = Offset(w * 0.68f, h * 0.34f),
                end = Offset(w * 0.94f, h * 0.66f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = xColor,
                start = Offset(w * 0.94f, h * 0.34f),
                end = Offset(w * 0.68f, h * 0.66f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CandleCountdownCard(
    candleProgress: CandleProgress,
    candleNowMillis: Long,
    selectedTimeframe: CandleTimeframe,
    candleEnabled: Boolean,
    candleSoundEnabled: Boolean,
    onSelectTimeframe: (CandleTimeframe) -> Unit,
    onToggleCandleEnabled: () -> Unit,
    onToggleCandleSound: () -> Unit,
    modifier: Modifier = Modifier,
    fullWidthBar: Boolean = false
) {
    var controlsVisible by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(0L) }

    // Auto-hide overlay controls after 8 seconds of inactivity
    LaunchedEffect(controlsVisible, lastInteractionMs) {
        if (controlsVisible) {
            delay(8_000L)
            controlsVisible = false
        }
    }

    val counterBadge = if (candleProgress.totalCandles > 0) {
        "${candleProgress.remainingCandles}/${candleProgress.totalCandles}"
    } else ""

    val totalMs = (candleProgress.totalSeconds * 1000L).coerceAtLeast(1000L)
    val elapsedMs = if (candleEnabled && candleProgress.isSessionActive && candleProgress.totalSeconds > 0L) {
        if (candleProgress.candleKey > 0L) {
            (candleNowMillis - candleProgress.candleKey * 1000L).coerceIn(0L, totalMs)
        } else {
            (candleProgress.progressFraction.coerceIn(0f, 1f) * totalMs).toLong().coerceIn(0L, totalMs)
        }
    } else 0L
    val remMs = (totalMs - elapsedMs).coerceIn(0L, totalMs)

    // Smooth monotonic fraction driven by 100ms tick (hits 1.0 right as remaining reaches 0s)
    val frac = if (candleEnabled && candleProgress.isSessionActive && candleProgress.totalSeconds > 0L) {
        (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // Sliding pill counts DOWN remaining seconds with HUNDREDTHS (e.g., 59.42s -> 0.00s, 299.42s -> 0.00s)
    val movingSecondText = remember(remMs, candleEnabled, candleProgress.isSessionActive, candleProgress.totalSeconds) {
        when {
            !candleEnabled -> "STOP"
            !candleProgress.isSessionActive -> "CLOSED"
            candleProgress.totalSeconds <= 600L -> String.format(Locale.US, "%.2fs", remMs / 1000.0)
            else -> "${kotlin.math.ceil(remMs / 1000.0).toLong()}s"
        }
    }

    // Half-height sleek bar; tapping anywhere reveals all labels & controls directly ON the bar
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(if (fullWidthBar) 26.dp else 32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ScoColors.NavyDarkest)
            .border(1.2.dp, ScoColors.Teal.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .clickable {
                controlsVisible = !controlsVisible
                if (controlsVisible) lastInteractionMs = System.currentTimeMillis()
            }
    ) {
        val barWidth = maxWidth
        val labelWidth = when {
            candleProgress.totalSeconds >= 100L && candleProgress.totalSeconds <= 600L -> if (fullWidthBar) 98.dp else 86.dp
            candleProgress.totalSeconds <= 600L -> if (fullWidthBar) 84.dp else 72.dp
            candleProgress.totalSeconds >= 10000L -> if (fullWidthBar) 86.dp else 72.dp
            else -> if (fullWidthBar) 72.dp else 62.dp
        }
        val movingOffsetX = remember(frac, barWidth, labelWidth, candleEnabled, candleProgress.isSessionActive) {
            if (!candleEnabled || !candleProgress.isSessionActive) {
                ((barWidth - labelWidth) / 2f).coerceAtLeast(2.dp)
            } else {
                (barWidth * frac - labelWidth / 2f)
                    .coerceIn(2.dp, (barWidth - labelWidth - 2.dp).coerceAtLeast(2.dp))
            }
        }

        // Yellow #FFCC00 (0%..90%) -> Red #E32934 (90%..100%)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillW = size.width * frac
            val yellowCap = size.width * 0.90f

            if (fillW > 0f) {
                drawRect(
                    color = ScoColors.CandleYellow,
                    topLeft = Offset.Zero,
                    size = Size(minOf(fillW, yellowCap), size.height)
                )
                if (fillW > yellowCap) {
                    drawRect(
                        color = ScoColors.CandleRed,
                        topLeft = Offset(yellowCap, 0f),
                        size = Size(fillW - yellowCap, size.height)
                    )
                }
            }

            // 50% midpoint cue marker
            val midX = size.width * 0.50f
            drawLine(
                color = if (frac >= 0.50f) ScoColors.CandleDarkText.copy(alpha = 0.45f) else ScoColors.Cream.copy(alpha = 0.35f),
                start = Offset(midX, 2.dp.toPx()),
                end = Offset(midX, size.height - 2.dp.toPx()),
                strokeWidth = 1.5.dp.toPx()
            )
            // 90% red-zone threshold marker
            drawLine(
                color = ScoColors.CandleRed.copy(alpha = if (frac >= 0.90f) 0.35f else 0.80f),
                start = Offset(yellowCap, 0f),
                end = Offset(yellowCap, size.height),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        // 2× larger bold sliding countdown pill touching the top & bottom borders of the bar
        if (!controlsVisible) {
            val overYellow = candleEnabled && candleProgress.isSessionActive && frac >= 0.08f && frac < 0.90f
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = movingOffsetX)
                    .width(labelWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        when {
                            !candleEnabled || !candleProgress.isSessionActive -> Color.Transparent
                            frac >= 0.90f -> ScoColors.CandleRed
                            overYellow -> ScoColors.CandleYellow.copy(alpha = 0.94f)
                            else -> ScoColors.NavyDarkest.copy(alpha = 0.84f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = movingSecondText,
                    color = when {
                        !candleEnabled || !candleProgress.isSessionActive -> ScoColors.Cream
                        frac >= 0.90f -> ScoColors.Cream
                        overYellow -> ScoColors.CandleDarkText
                        else -> ScoColors.Cream
                    },
                    fontSize = if (fullWidthBar) 20.sp else 18.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-1.1).sp,
                    lineHeight = if (fullWidthBar) 20.sp else 18.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Tap-to-reveal overlay showing ALL labels & controls directly ON the bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(animationSpec = tween(140)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ScoColors.NavyDarkest.copy(alpha = 0.86f))
                    .clickable { controlsVisible = false }
                    .padding(horizontal = 8.dp)
            ) {
                // LEFT: start time + CANDLE tf + counter
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = candleProgress.windowStartText,
                        color = ScoColors.Cream,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (fullWidthBar) "CANDLE ${selectedTimeframe.label}" else selectedTimeframe.label,
                        color = ScoColors.TealLight,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    if (counterBadge.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(ScoColors.Navy)
                                .border(0.8.dp, ScoColors.TealLight.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 3.dp)
                        ) {
                            Text(
                                text = counterBadge,
                                color = ScoColors.Cream,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }

                // RIGHT: 1m..1D + STOP + Windows speaker + end time
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (fullWidthBar) 18.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CandleTimeframe.entries.forEach { tf ->
                            val selected = tf == selectedTimeframe
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (selected) ScoColors.IndigoBright else ScoColors.Navy)
                                    .border(
                                        width = if (selected) 1.dp else 0.8.dp,
                                        color = if (selected) ScoColors.TealLight else ScoColors.ClearBlue,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable {
                                        onSelectTimeframe(tf)
                                        lastInteractionMs = System.currentTimeMillis()
                                    }
                                    .padding(horizontal = if (fullWidthBar) 6.dp else 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = tf.label,
                                    color = if (selected) ScoColors.Cream else ScoColors.CreamMuted,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 9.5.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(if (fullWidthBar) 12.dp else 6.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (candleEnabled) ScoColors.LossBg else ScoColors.SelectedGreen)
                            .border(
                                width = 0.8.dp,
                                color = if (candleEnabled) ScoColors.Loss else ScoColors.Cream.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(4.dp)
                            )
                            .clickable {
                                onToggleCandleEnabled()
                                lastInteractionMs = System.currentTimeMillis()
                            }
                            .padding(horizontal = if (fullWidthBar) 6.dp else 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (candleEnabled) "■ STOP" else "▶ START",
                            color = ScoColors.Cream,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 9.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(if (fullWidthBar) 24.dp else 8.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (candleSoundEnabled) ScoColors.CoastGuard else ScoColors.Navy)
                            .border(
                                width = 0.8.dp,
                                color = if (candleSoundEnabled) ScoColors.TealLight else ScoColors.ClearBlue,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .clickable {
                                onToggleCandleSound()
                                lastInteractionMs = System.currentTimeMillis()
                            }
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        WindowsSpeakerIcon(enabled = candleSoundEnabled, tint = ScoColors.Cream)
                    }

                    Spacer(modifier = Modifier.width(if (fullWidthBar) 8.dp else 5.dp))

                    Text(
                        text = candleProgress.windowEndText,
                        color = ScoColors.Cream,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchlistAccordionCard(
    watchlist: List<WatchlistItem>,
    activeId: String,
    quotesMap: Map<String, InstrumentQuote>,
    expanded: Boolean,
    dailySweepRunning: Boolean,
    onToggleExpand: () -> Unit,
    onSelectItem: (WatchlistItem) -> Unit,
    onToggleMonitor: (WatchlistItem) -> Unit,
    onToggleDisplay: (WatchlistItem) -> Unit,
    onRemoveItem: (WatchlistItem) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHomeSetup: () -> Unit,
    onRefreshAll24h: () -> Unit,
    maxListHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val monitoredCount = watchlist.count { it.isMonitored }
    val displayedCount = watchlist.count { it.isDisplayed }
    val sortedItems = remember(watchlist, activeId) {
        watchlist.sortedWith(
            compareByDescending<WatchlistItem> { it.id == activeId }
                .thenByDescending { it.isDisplayed }
                .thenByDescending { it.isMonitored }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact && !expanded) 12.dp else 16.dp))
            .background(ScoColors.NavyCard)
            .border(1.5.dp, ScoColors.Teal.copy(alpha = 0.75f), RoundedCornerShape(if (compact && !expanded) 12.dp else 16.dp))
    ) {
        // Ultra-compact collapsed header (~5% shorter + full "ROTATE" word)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() }
                .padding(horizontal = 10.dp, vertical = if (compact && !expanded) 4.dp else 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (expanded) "▼ Watchlist (${watchlist.size}/${StockClockLimits.MAX_SAVED_ITEMS})" else "▶ Switch (${watchlist.size}/${StockClockLimits.MAX_SAVED_ITEMS})",
                    color = ScoColors.Cream,
                    fontSize = if (compact && !expanded) 11.5.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "ROTATE: $displayedCount",
                    color = ScoColors.Gain,
                    fontSize = if (compact && !expanded) 10.sp else 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "★$monitoredCount/${StockClockLimits.MAX_MONITORED_ITEMS}",
                    color = ScoColors.TealLight,
                    fontSize = if (compact && !expanded) 10.sp else 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ScoColors.IndigoBright)
                    .border(1.dp, ScoColors.TealLight.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .clickable { onOpenAdd() }
                    .padding(horizontal = if (compact && !expanded) 9.dp else 10.dp, vertical = if (compact && !expanded) 2.5.dp else 5.dp)
            ) {
                Text("+ Add", color = ScoColors.Cream, fontSize = if (compact && !expanded) 10.sp else 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (dailySweepRunning) "Updating 24h queue…" else "★ Track • SHOW Rotate • Tap row to view",
                        color = ScoColors.CreamMuted,
                        fontSize = 10.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Home",
                            color = ScoColors.CreamSoft,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ScoColors.NavyDeep)
                                .clickable { onOpenHomeSetup() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                        Text(
                            text = "Data",
                            color = ScoColors.Cream,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ScoColors.NavyDeep)
                                .clickable { onOpenHistory() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                        Text(
                            text = "Refresh 24h",
                            color = ScoColors.TealLight,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ScoColors.NavyDeep)
                                .clickable(enabled = !dailySweepRunning) { onRefreshAll24h() }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxListHeight),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(sortedItems, key = { it.id }) { item ->
                        val isActive = item.id == activeId
                        val q = quotesMap[item.id]
                        val qUp = (q?.changePct ?: 0.0) >= 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) ScoColors.SelectedGreen.copy(alpha = 0.28f) else ScoColors.NavyDeep
                                )
                                .border(
                                    width = if (isActive) 2.dp else 1.dp,
                                    color = if (isActive) ScoColors.SelectedGreen else ScoColors.NavyBorder.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectItem(item) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (item.isMonitored) "★" else "☆",
                                color = if (isActive) ScoColors.SelectedGreen else if (item.isMonitored) ScoColors.Cream else ScoColors.CreamMuted.copy(alpha = 0.6f),
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clickable { onToggleMonitor(item) }
                                    .padding(end = 6.dp)
                            )
                            // Separate DISPLAY / ROTATION toggle beside star!
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (item.isDisplayed) ScoColors.SelectedGreen.copy(alpha = 0.85f) else ScoColors.Navy)
                                    .border(
                                        width = 1.dp,
                                        color = if (item.isDisplayed) ScoColors.Cream.copy(alpha = 0.65f) else ScoColors.NavyBorder,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onToggleDisplay(item) }
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (item.isDisplayed) "SHOW" else "HIDE",
                                    color = if (item.isDisplayed) ScoColors.Cream else ScoColors.CreamMuted,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = item.symbol,
                                        color = ScoColors.Cream,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = item.exchangeLabel,
                                        color = if (isActive) ScoColors.CreamSoft else ScoColors.TealLight,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val tierBadge = when {
                                        isActive -> "LIVE"
                                        item.isMonitored -> "★"
                                        else -> "24h"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isActive) ScoColors.SelectedGreen else ScoColors.Navy)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            tierBadge,
                                            color = if (isActive) ScoColors.Cream else ScoColors.CreamSoft,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Text(
                                    text = item.displayName,
                                    color = ScoColors.CreamMuted,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = q?.let { Formatters.formatPrice(it.currentPrice, it.currency) } ?: "—",
                                    color = ScoColors.Cream,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = q?.let { Formatters.formatSignedPct(it.changePct) } ?: "pending",
                                    color = if (q == null) ScoColors.CreamMuted else if (qUp) ScoColors.Gain else ScoColors.Loss,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "×",
                                color = ScoColors.CreamMuted.copy(alpha = 0.7f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onRemoveItem(item) }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

// ============================================================
// Compose Previews
// ============================================================

private fun sampleAaplItem() = WatchlistItem(
    id = "AAPL",
    symbol = "AAPL",
    displayName = "Apple Inc.",
    exchangeLabel = "NASDAQ",
    dataSource = DataSourceType.YAHOO,
    isMonitored = true
)

private fun sampleAaplQuote() = InstrumentQuote(
    id = "AAPL",
    symbol = "AAPL",
    name = "Apple Inc.",
    exchangeLabel = "NASDAQ",
    currency = "USD",
    currentPrice = 345.67,
    prevClose = 342.10,
    regularClose = 345.67,
    changeAbs = 3.57,
    changePct = 1.04,
    volume = 42_180_900L,
    turnoverValue = 14_580_000_000.0,
    dayLow = 341.50,
    dayHigh = 347.20,
    sessionTag = "EXTENDED",
    isExtendedSession = true,
    source = DataSourceType.YAHOO,
    quoteTimestampMillis = 1797626134000L,
    fetchedAtMillis = 1797626140000L,
    intradaySeries = listOf(342.1, 342.8, 343.4, 342.9, 344.2, 345.1, 344.8, 345.9, 346.4, 345.2, 345.5, 345.67)
)

@Preview(name = "StockClockOne Landscape (Hold Off)", widthDp = 915, heightDp = 412)
@Composable
fun StockClockOneLandscapePreview() {
    val item = sampleAaplItem()
    val quote = sampleAaplQuote()
    val sampleOpt = OptionsSnapshot(
        itemId = item.id,
        sourceLabel = "DB/ONV",
        nearestExpiry = "2027-01-13",
        callCountOrVol = 5341L,
        putCountOrVol = 1703L,
        metricUnit = "CNT",
        dominantSide = "CALL",
        topCallStrike = 780.0,
        topPutStrike = 800.0,
        topCallLeverage = 11.1,
        topPutLeverage = 10.1
    )
    val gpwProfile = ExchangeSessionEngine.resolveProfile(WatchlistItem("HOME", "PKN.WA", "GPW", "GPW"))
    StockClockOneTheme {
        StockClockOneContent(
            activeItem = item,
            activeQuote = quote,
            activeOptions = sampleOpt,
            profile = ExchangeSessionEngine.resolveProfile(item),
            sessionStatus = SessionStatus("CLOSED", "Weekend • Retail Early Mon 08:00 CET", "11h 40m 15s", SessionTone.CLOSED, false),
            activeIndex = ExchangeIndexQuote("DE", "DAX", "^GDAXI", 23412.5, 0.84),
            homeProfile = gpwProfile,
            homeSessionStatus = SessionStatus("CLOSED", "Weekend • Mon 09:00 CET", "12h 40m 15s", SessionTone.CLOSED, false),
            homeIndex = ExchangeIndexQuote("GPW", "WIG20", "WIG20.WA", 4044.0, -0.32),
            candleProgress = CandleProgress(CandleTimeframe.M5, 165, 300, 135, 0.55f, "20:15", "20:20", true, "Berlin", remainingCandles = 232, totalCandles = 1440),
            selectedTimeframe = CandleTimeframe.M5,
            chartMode = ChartMode.LINE,
            activeCandles = emptyList(),
            candleEnabled = true,
            candleSoundEnabled = true,
            autoCyclePaused = false,
            homeZoneId = "Europe/Warsaw",
            homeLabel = "WARSAW (PL)",
            nowMillis = 1797626134400L,
            candleNowMillis = 1797626134400L,
            watchlist = DefaultWatchlist.initialItems(),
            quotesMap = mapOf(item.id to quote),
            accordionExpanded = false,
            dailySweepRunning = false,
            onSelectTimeframe = {},
            onToggleChartMode = {},
            onToggleCandleEnabled = {},
            onToggleCandleSound = {},
            onToggleAccordion = {},
            onSelectItem = {},
            onNextItem = {},
            onPrevItem = {},
            onToggleHold = {},
            onToggleMonitor = {},
            onToggleDisplay = {},
            onRemoveItem = {},
            onOpenAdd = {},
            onOpenHistory = {},
            onOpenHomeSetup = {},
            onRefreshAll24h = {}
        )
    }
}

@Preview(name = "StockClockOne Portrait", widthDp = 412, heightDp = 915)
@Composable
fun StockClockOnePortraitPreview() {
    val item = sampleAaplItem()
    val quote = sampleAaplQuote()
    val gpwProfile = ExchangeSessionEngine.resolveProfile(WatchlistItem("HOME", "PKN.WA", "GPW", "GPW"))
    StockClockOneTheme {
        StockClockOneContent(
            activeItem = item,
            activeQuote = quote,
            activeOptions = null,
            profile = ExchangeSessionEngine.resolveProfile(item),
            sessionStatus = SessionStatus("RETAIL LATE", "Late Xetra • closes 22:00", "24:26", SessionTone.EXTENDED, true),
            activeIndex = ExchangeIndexQuote("DE", "DAX", "^GDAXI", 23412.5, 0.84),
            homeProfile = gpwProfile,
            homeSessionStatus = SessionStatus("CLOSED", "Closed • Mon 09:00 CET", "11h 24m", SessionTone.CLOSED, false),
            homeIndex = ExchangeIndexQuote("GPW", "WIG20", "WIG20.WA", 4044.0, -0.32),
            candleProgress = CandleProgress(CandleTimeframe.M5, 282, 300, 18, 0.94f, "21:30", "21:35", true, "Berlin", remainingCandles = 54, totalCandles = 54),
            selectedTimeframe = CandleTimeframe.M5,
            chartMode = ChartMode.LINE,
            activeCandles = emptyList(),
            candleEnabled = true,
            candleSoundEnabled = false,
            autoCyclePaused = true,
            homeZoneId = "Europe/Warsaw",
            homeLabel = "WARSAW (PL)",
            nowMillis = 1797626134700L,
            candleNowMillis = 1797626134700L,
            watchlist = DefaultWatchlist.initialItems(),
            quotesMap = mapOf(item.id to quote),
            accordionExpanded = false,
            dailySweepRunning = false,
            onSelectTimeframe = {},
            onToggleChartMode = {},
            onToggleCandleEnabled = {},
            onToggleCandleSound = {},
            onToggleAccordion = {},
            onSelectItem = {},
            onNextItem = {},
            onPrevItem = {},
            onToggleHold = {},
            onToggleMonitor = {},
            onToggleDisplay = {},
            onRemoveItem = {},
            onOpenAdd = {},
            onOpenHistory = {},
            onOpenHomeSetup = {},
            onRefreshAll24h = {}
        )
    }
}
