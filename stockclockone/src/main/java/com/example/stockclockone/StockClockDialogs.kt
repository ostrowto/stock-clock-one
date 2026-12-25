package com.example.stockclockone

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeSetupDialog(
    currentZoneId: String,
    currentLabel: String,
    isFirstRun: Boolean,
    onDismiss: () -> Unit,
    onSave: (zoneId: String, label: String, preferredExchange: String?) -> Unit
) {
    val detected = remember { HomeClockPresets.detectFromDevice() }
    val presets = remember(detected) {
        if (HomeClockPresets.all.any { it.zoneId.equals(detected.zoneId, ignoreCase = true) }) {
            HomeClockPresets.all
        } else {
            listOf(detected) + HomeClockPresets.all
        }
    }

    var selectedPreset by remember {
        mutableStateOf(
            presets.firstOrNull { it.zoneId.equals(currentZoneId, ignoreCase = true) } ?: detected
        )
    }
    var selectedExchange by remember(selectedPreset) {
        mutableStateOf(selectedPreset.defaultExchangeTag)
    }

    val exchanges = remember {
        listOf(
            "US" to "US (NYSE/NASDAQ)",
            "XETR" to "Xetra (DE)",
            "XFRA" to "Frankfurt (DE)",
            "GPW" to "GPW Warsaw",
            "TSE" to "Tokyo (TSE)",
            "KRX" to "Seoul (KRX)",
            "TADAWUL" to "Riyadh"
        )
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Dialog(
        onDismissRequest = { if (!isFirstRun) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !isFirstRun)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = if (isLandscape) 370.dp else 620.dp),
            shape = RoundedCornerShape(20.dp),
            color = ScoColors.NavyCard,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .border(1.5.dp, ScoColors.Teal, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 7.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFirstRun) "Setup Home Clock & Exchange" else "Home Clock & Exchange",
                            color = ScoColors.Cream,
                            fontSize = if (isLandscape) 16.sp else 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Detected device timezone: ${detected.zoneId} (${detected.label}) • Current: $currentLabel",
                            color = ScoColors.TealLight,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isFirstRun) {
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = ScoColors.CreamMuted)
                        }
                    }
                }

                // Quick exchange selector row
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Primary exchange (optional jump on save):",
                        color = ScoColors.CreamSoft,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(exchanges) { (tag, title) ->
                            val selected = selectedExchange == tag
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) ScoColors.SelectedGreen.copy(alpha = 0.3f) else ScoColors.NavyDeep)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) ScoColors.SelectedGreen else ScoColors.NavyBorder,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable { selectedExchange = tag }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = title,
                                    color = ScoColors.Cream,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Home city/timezone grid
                Text(
                    text = "Select your Home clock:",
                    color = ScoColors.CreamSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isLandscape) 4 else 2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(presets) { preset ->
                        val isSelected = selectedPreset.zoneId == preset.zoneId
                        val isDetected = preset.zoneId.equals(detected.zoneId, ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) ScoColors.IndigoBright else ScoColors.NavyDeep)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) ScoColors.Cream else ScoColors.NavyBorder.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedPreset = preset }
                                .padding(horizontal = 9.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = preset.label + if (isDetected) " •" else "",
                                color = ScoColors.Cream,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preset.zoneId,
                                color = if (isSelected) ScoColors.CreamSoft else ScoColors.CreamMuted,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            onSave(selectedPreset.zoneId, selectedPreset.label, selectedExchange)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScoColors.SelectedGreen,
                            contentColor = ScoColors.Cream
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isFirstRun) "Start with ${selectedPreset.label}" else "Save",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddInstrumentDialog(
    savedCount: Int,
    monitoredCount: Int,
    onDismiss: () -> Unit,
    onAdd: (SearchSuggestion) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SearchSuggestion>>(emptyList()) }
    var searchedOnce by remember { mutableStateOf(false) }

    val quickChips = remember {
        listOf(
            "AAPL" to "Apple (NASDAQ)",
            "NVDA" to "NVIDIA (US)",
            "CDR.WA" to "CD Projekt (GPW)",
            "7203.T" to "Toyota (JP)",
            "005930.KS" to "Samsung (KR)",
            "2222.SR" to "Aramco (SA)",
            "SPY" to "S&P 500 ETF",
            "BTC-USD" to "Bitcoin"
        )
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            searchedOnce = false
            return@LaunchedEffect
        }
        delay(280L)
        searching = true
        results = StockDataEngine.searchInstruments(q)
        searching = false
        searchedOnce = true
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = if (isLandscape) 370.dp else 600.dp),
            shape = RoundedCornerShape(22.dp),
            color = ScoColors.NavyCard,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, ScoColors.NavyBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = if (isLandscape) 10.dp else 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Add instrument",
                            color = ScoColors.Cream,
                            fontSize = if (isLandscape) 17.sp else 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Saved $savedCount/${StockClockLimits.MAX_SAVED_ITEMS} • Tracked ★ $monitoredCount/${StockClockLimits.MAX_MONITORED_ITEMS}",
                            color = ScoColors.TealLight,
                            fontSize = 11.5.sp
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = ScoColors.CreamMuted)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Type ticker, name or ISIN (e.g. AAPL, MSFT, DE0007164600, 7203.T)",
                            color = ScoColors.CreamMuted.copy(alpha = 0.7f),
                            fontSize = 12.5.sp
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ScoColors.Cream,
                        unfocusedBorderColor = ScoColors.Teal,
                        focusedTextColor = ScoColors.Cream,
                        unfocusedTextColor = ScoColors.Cream,
                        cursorColor = ScoColors.Cream,
                        focusedContainerColor = ScoColors.NavyDeep,
                        unfocusedContainerColor = ScoColors.NavyDeep
                    ),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text = "Quick suggestions (worldwide + Deutsche Börse XETR/XFRA):",
                    color = ScoColors.CreamMuted,
                    fontSize = 10.5.sp
                )
                Spacer(modifier = Modifier.height(5.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickChips) { (code, label) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ScoColors.Navy)
                                .border(1.dp, ScoColors.Teal.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { query = code }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(label, color = ScoColors.Cream, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                when {
                    searching -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = ScoColors.Cream, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                Text("Searching global exchanges…", color = ScoColors.CreamMuted, fontSize = 12.5.sp)
                            }
                        }
                    }
                    results.isEmpty() && searchedOnce -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No matches for \"$query\". Try a ticker (e.g. AAPL, PKO.WA) or an ISIN.",
                                color = ScoColors.CreamMuted,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    results.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Supported markets:", color = ScoColors.Cream, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "• Germany (native Deutsche Börse API): enter ISIN (e.g. DE0007164600) for XETR & XFRA\n" +
                                    "• US (NASDAQ/NYSE 23/5): NVDA, AAPL, MSFT, SPY\n" +
                                    "• Poland (GPW): .WA suffix (PKO.WA, CDR.WA, KGH.WA)\n" +
                                    "• Japan (.T), Korea (.KS/.KQ), Saudi Arabia (.SR), FX (EURUSD=X), Crypto (BTC-USD)",
                                color = ScoColors.CreamMuted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(results) { s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ScoColors.NavyDeep)
                                        .border(
                                            1.dp,
                                            if (s.dataSource == DataSourceType.DEUTSCHE_BOERSE) ScoColors.IndigoBright else ScoColors.NavyBorder.copy(alpha = 0.5f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            if (savedCount < StockClockLimits.MAX_SAVED_ITEMS) {
                                                onAdd(s)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = s.symbol,
                                                color = ScoColors.Cream,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (s.dataSource == DataSourceType.DEUTSCHE_BOERSE) ScoColors.Indigo else ScoColors.TealDark
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = if (s.dataSource == DataSourceType.DEUTSCHE_BOERSE) "${s.exchangeLabel} • DB" else s.exchangeLabel,
                                                    color = ScoColors.Cream,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Text(
                                            text = s.name,
                                            color = ScoColors.CreamMuted,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            if (savedCount < StockClockLimits.MAX_SAVED_ITEMS) {
                                                scope.launch { onAdd(s) }
                                            }
                                        },
                                        enabled = savedCount < StockClockLimits.MAX_SAVED_ITEMS,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ScoColors.Indigo,
                                            contentColor = ScoColors.Cream
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Add", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun History1YearDialog(
    item: WatchlistItem,
    currency: String,
    rows: List<DailyHistoryPoint>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRange by remember { mutableStateOf(HistoryRange.D90) }
    val filteredRows = remember(rows, selectedRange) {
        if (selectedRange == HistoryRange.Y1 || rows.isEmpty()) {
            rows
        } else {
            val days = selectedRange.days ?: 90L
            val newestDate = runCatching { java.time.LocalDate.parse(rows.first().tradeDate) }.getOrNull()
            if (newestDate != null) {
                val cutoff = newestDate.minusDays(days)
                rows.filter { r ->
                    runCatching { !java.time.LocalDate.parse(r.tradeDate).isBefore(cutoff) }.getOrDefault(false)
                }.ifEmpty { rows.take(days.toInt()) }
            } else {
                rows.take(days.toInt())
            }
        }
    }

    val periodHigh = remember(filteredRows) { filteredRows.maxOfOrNull { it.highPrice } ?: 0.0 }
    val periodLow = remember(filteredRows) { filteredRows.minOfOrNull { it.lowPrice } ?: 0.0 }
    val periodChangePct = remember(filteredRows) {
        if (filteredRows.size >= 2) {
            val newest = filteredRows.first().closePrice
            val oldest = filteredRows.last().openPrice.takeIf { it > 0.0 } ?: filteredRows.last().closePrice
            if (oldest > 0.0) ((newest - oldest) / oldest) * 100.0 else 0.0
        } else {
            0.0
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .then(if (isLandscape) Modifier.fillMaxHeight(0.94f) else Modifier.heightIn(max = 670.dp)),
            shape = RoundedCornerShape(22.dp),
            color = ScoColors.NavyCard,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, ScoColors.NavyBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = if (isLandscape) 10.dp else 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Data: ${item.symbol} (${item.exchangeLabel})",
                            color = ScoColors.Cream,
                            fontSize = if (isLandscape) 15.5.sp else 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Local SQLite DB • ${filteredRows.size}/${rows.size} trading days (${selectedRange.label})",
                            color = ScoColors.TealLight,
                            fontSize = if (isLandscape) 10.5.sp else 11.5.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isLandscape) {
                            HistoryRange.entries.forEach { range ->
                                val selected = selectedRange == range
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) ScoColors.Indigo else ScoColors.NavyDeep)
                                        .border(1.dp, if (selected) ScoColors.Cream.copy(alpha = 0.7f) else ScoColors.NavyBorder, RoundedCornerShape(9.dp))
                                        .clickable { selectedRange = range }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(range.label, color = ScoColors.Cream, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(ScoColors.TealDark)
                                    .clickable(enabled = !isLoading) { onRefresh() }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(if (isLoading) "Loading…" else "Refresh", color = ScoColors.Cream, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = ScoColors.CreamMuted)
                        }
                    }
                }

                if (!isLandscape) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            HistoryRange.entries.forEach { range ->
                                val selected = selectedRange == range
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) ScoColors.Indigo else ScoColors.NavyDeep)
                                        .border(1.dp, if (selected) ScoColors.Cream.copy(alpha = 0.7f) else ScoColors.NavyBorder, RoundedCornerShape(10.dp))
                                        .clickable { selectedRange = range }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(range.label, color = ScoColors.Cream, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ScoColors.TealDark)
                                .clickable(enabled = !isLoading) { onRefresh() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isLoading) "Loading…" else "Refresh 1Y",
                                color = ScoColors.Cream,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

                if (filteredRows.isNotEmpty()) {
                    val chartSeries = remember(filteredRows) { filteredRows.reversed().map { it.closePrice } }

                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ScoColors.NavyDeep)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatCell("LOW", Formatters.formatPriceCompact(periodLow, currency), ScoColors.Loss)
                                    StatCell("HIGH", Formatters.formatPriceCompact(periodHigh, currency), ScoColors.Gain)
                                    StatCell(
                                        "CHANGE",
                                        Formatters.formatSignedPct(periodChangePct),
                                        if (periodChangePct >= 0) ScoColors.Gain else ScoColors.Loss
                                    )
                                }
                                HistorySparkline(
                                    values = chartSeries,
                                    isPositive = periodChangePct >= 0.0,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ScoColors.NavyDeep)
                                        .border(1.dp, ScoColors.NavyBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                )
                                Text(
                                    text = "\"MID\" from 1H bars (~60 days) and appended locally each trading day.",
                                    color = ScoColors.CreamMuted.copy(alpha = 0.78f),
                                    fontSize = 9.5.sp
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ScoColors.Navy)
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text("DATE", color = ScoColors.Cream, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                                    Text("OPEN", color = ScoColors.Cream, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text("MID", color = ScoColors.TealLight, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text("CLOSE", color = ScoColors.Cream, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text("VOL", color = ScoColors.CreamMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    items(filteredRows) { row ->
                                        val isDayUp = row.closePrice >= row.openPrice
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(row.tradeDate, color = ScoColors.CreamMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1.3f))
                                            Text(Formatters.formatPriceCompact(row.openPrice, currency), color = ScoColors.CreamSoft, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                            Text(row.midPrice?.let { Formatters.formatPriceCompact(it, currency) } ?: "—", color = ScoColors.TealLight, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                            Text(Formatters.formatPriceCompact(row.closePrice, currency), color = if (isDayUp) ScoColors.Gain else ScoColors.Loss, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                            Text(Formatters.formatVolumeShort(row.volume), color = ScoColors.CreamMuted, fontSize = 10.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                                        }
                                        HorizontalDivider(color = ScoColors.NavyBorder.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ScoColors.NavyDeep)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatCell("LOW", Formatters.formatPriceCompact(periodLow, currency), ScoColors.Loss)
                            StatCell("HIGH", Formatters.formatPriceCompact(periodHigh, currency), ScoColors.Gain)
                            StatCell(
                                "CHANGE",
                                Formatters.formatSignedPct(periodChangePct),
                                if (periodChangePct >= 0) ScoColors.Gain else ScoColors.Loss
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        HistorySparkline(
                            values = chartSeries,
                            isPositive = periodChangePct >= 0.0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ScoColors.NavyDeep)
                                .border(1.dp, ScoColors.NavyBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ScoColors.Navy)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("DATE", color = ScoColors.Cream, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                            Text("OPEN", color = ScoColors.Cream, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("MID", color = ScoColors.TealLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("CLOSE", color = ScoColors.Cream, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("VOL", color = ScoColors.CreamMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                        ) {
                            items(filteredRows) { row ->
                                val isDayUp = row.closePrice >= row.openPrice
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(row.tradeDate, color = ScoColors.CreamMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1.3f))
                                    Text(Formatters.formatPriceCompact(row.openPrice, currency), color = ScoColors.CreamSoft, fontSize = 11.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text(row.midPrice?.let { Formatters.formatPriceCompact(it, currency) } ?: "—", color = ScoColors.TealLight, fontSize = 11.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text(Formatters.formatPriceCompact(row.closePrice, currency), color = if (isDayUp) ScoColors.Gain else ScoColors.Loss, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                    Text(Formatters.formatVolumeShort(row.volume), color = ScoColors.CreamMuted, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                                }
                                HorizontalDivider(color = ScoColors.NavyBorder.copy(alpha = 0.25f))
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Note: \"MID\" is populated from 1H bars for ~60 days back and updated locally each day.",
                            color = ScoColors.CreamMuted.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = ScoColors.Cream)
                                Text("Loading 1-year history…", color = ScoColors.CreamMuted, fontSize = 13.sp)
                            }
                        } else {
                            Text(
                                "No cached history yet. Tap \"Refresh 1Y\" to download into local storage.",
                                color = ScoColors.CreamMuted,
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = ScoColors.CreamMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun HistorySparkline(
    values: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isPositive) ScoColors.Gain else ScoColors.Loss
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: return@Canvas
        val maxVal = values.maxOrNull() ?: return@Canvas
        val span = (maxVal - minVal).takeIf { it > 1e-6 } ?: 1.0

        val w = size.width
        val h = size.height
        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1).toFloat()) * w
            val y = h - (((v - minVal) / span).toFloat() * h)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == values.lastIndex) {
                fillPath.lineTo(x, h)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val lastY = h - (((values.last() - minVal) / span).toFloat() * h)
        drawCircle(color = ScoColors.Cream, radius = 5f, center = Offset(w, lastY))
    }
}
