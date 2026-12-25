package com.example.stockclockone

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

object NtpTimeProvider {
    @Volatile
    var timeOffsetMillis: Long = 0L
        private set

    private val _status = MutableStateFlow(NtpStatus())
    val status: StateFlow<NtpStatus> = _status

    fun nowAtomicMillis(): Long = System.currentTimeMillis() + timeOffsetMillis

    suspend fun sync(): NtpStatus = withContext(Dispatchers.IO) {
        val ntpServers = listOf("time.google.com", "time.cloudflare.com", "pool.ntp.org")
        for (server in ntpServers) {
            var socket: DatagramSocket? = null
            try {
                val address = InetAddress.getByName(server)
                val buffer = ByteArray(48)
                buffer[0] = 0b00100011.toByte()

                socket = DatagramSocket().apply { soTimeout = 3000 }
                val t0 = System.currentTimeMillis()
                socket.send(DatagramPacket(buffer, buffer.size, address, 123))
                socket.receive(DatagramPacket(buffer, buffer.size))
                val t3 = System.currentTimeMillis()

                val secondsSince1900 =
                    ((buffer[40].toLong() and 0xFFL) shl 24) or
                        ((buffer[41].toLong() and 0xFFL) shl 16) or
                        ((buffer[42].toLong() and 0xFFL) shl 8) or
                        (buffer[43].toLong() and 0xFFL)
                val fraction =
                    ((buffer[44].toLong() and 0xFFL) shl 24) or
                        ((buffer[45].toLong() and 0xFFL) shl 16) or
                        ((buffer[46].toLong() and 0xFFL) shl 8) or
                        (buffer[47].toLong() and 0xFFL)

                val secondsSince1970 = secondsSince1900 - 2208988800L
                val fractionMillis = (fraction * 1000L) shr 32
                val serverTime = (secondsSince1970 * 1000L) + fractionMillis

                val roundTrip = (t3 - t0).coerceAtLeast(0L)
                val atomicTime = serverTime + (roundTrip / 2L)
                timeOffsetMillis = atomicTime - t3

                val newStatus = NtpStatus(
                    isSynced = true,
                    offsetMillis = timeOffsetMillis,
                    roundTripMillis = roundTrip,
                    server = server,
                    lastSyncMillis = t3 + timeOffsetMillis
                )
                _status.value = newStatus
                return@withContext newStatus
            } catch (_: Exception) {
                // try next NTP server
            } finally {
                runCatching { socket?.close() }
            }
        }

        // HTTPS Date fallback if UDP 123 is blocked by firewall/carrier
        try {
            val t0 = System.currentTimeMillis()
            val conn = (URL("https://www.google.com").openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 3000
                readTimeout = 3000
            }
            val date = conn.date
            val t1 = System.currentTimeMillis()
            conn.disconnect()
            if (date > 0L) {
                val rtt = (t1 - t0).coerceAtLeast(0L)
                timeOffsetMillis = (date + rtt / 2L) - t1
                val newStatus = NtpStatus(
                    isSynced = true,
                    offsetMillis = timeOffsetMillis,
                    roundTripMillis = rtt,
                    server = "HTTPS Date",
                    lastSyncMillis = t1 + timeOffsetMillis
                )
                _status.value = newStatus
                return@withContext newStatus
            }
        } catch (_: Exception) {
        }

        _status.value
    }
}

object ExchangeSessionEngine {
    val WARSAW_ZONE: ZoneId = ZoneId.of("Europe/Warsaw")
    private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun resolveProfile(item: WatchlistItem): ExchangeProfile {
        val sym = item.symbol.uppercase(Locale.US)
        val ex = item.exchangeLabel.uppercase(Locale.US)
        val mic = item.mic?.uppercase(Locale.US) ?: ""
        return when {
            mic == "XETR" || ex == "XETR" -> ExchangeProfile(
                ExchangeKind.DE_XETR, "XETR", "Deutsche Börse Xetra", "Europe/Berlin"
            )
            mic == "XFRA" || ex == "XFRA" || sym.endsWith(".F") -> ExchangeProfile(
                ExchangeKind.DE_XFRA, "XFRA", "Börse Frankfurt", "Europe/Berlin"
            )
            sym.endsWith(".DE") -> ExchangeProfile(
                ExchangeKind.DE_XETR, "XETR", "Xetra / Niemcy", "Europe/Berlin"
            )
            sym.endsWith(".WA") || ex == "GPW" || ex == "WSE" -> ExchangeProfile(
                ExchangeKind.PL_GPW, "GPW", "GPW Warsaw", "Europe/Warsaw"
            )
            sym.endsWith(".T") || ex == "TSE" || ex == "JPX" -> ExchangeProfile(
                ExchangeKind.JP_TSE, "TSE", "Tokyo (TSE)", "Asia/Tokyo"
            )
            sym.endsWith(".KS") || sym.endsWith(".KQ") || ex == "KRX" -> ExchangeProfile(
                ExchangeKind.KR_KRX, "KRX", "Seoul (KRX)", "Asia/Seoul"
            )
            sym.endsWith(".SR") || ex == "TADAWUL" || ex == "SAU" -> ExchangeProfile(
                ExchangeKind.SA_TADAWUL, "TADAWUL", "Riyadh (Tadawul)", "Asia/Riyadh"
            )
            sym.endsWith("=X") || ex == "FX" -> ExchangeProfile(
                ExchangeKind.FX_24X5, "FX", "FX Market 24/5", "UTC"
            )
            (sym.endsWith("-USD") || sym.endsWith("-EUR") || ex == "CRYPTO") -> ExchangeProfile(
                ExchangeKind.CRYPTO_24X7, "CRYPTO", "Crypto 24/7", "UTC"
            )
            sym.endsWith(".L") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "LSE", "London (LSE)", "Europe/London"
            )
            sym.endsWith(".PA") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "EPA", "Euronext Paris", "Europe/Paris"
            )
            sym.endsWith(".AS") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "AMS", "Euronext Amsterdam", "Europe/Amsterdam"
            )
            sym.endsWith(".SW") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "SIX", "Zurich (SIX)", "Europe/Zurich"
            )
            sym.endsWith(".MI") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "MIL", "Milan (BIT)", "Europe/Rome"
            )
            sym.endsWith(".MC") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "BME", "Madrid (BME)", "Europe/Madrid"
            )
            sym.endsWith(".ST") -> ExchangeProfile(
                ExchangeKind.EU_GENERAL, "STO", "Stockholm (OMX)", "Europe/Stockholm"
            )
            else -> ExchangeProfile(
                ExchangeKind.US_23X5,
                if (ex.isBlank()) "US" else ex,
                "New York (23/5)",
                "America/New_York"
            )
        }
    }

    fun exchangeShortCity(profile: ExchangeProfile): String = when (profile.kind) {
        ExchangeKind.US_23X5 -> "NEW YORK (ET)"
        ExchangeKind.DE_XETR -> "FRANKFURT • XETRA"
        ExchangeKind.DE_XFRA -> "FRANKFURT • FWB"
        ExchangeKind.PL_GPW -> "GPW WARSAW"
        ExchangeKind.JP_TSE -> "TOKYO (JST)"
        ExchangeKind.KR_KRX -> "SEOUL (KST)"
        ExchangeKind.SA_TADAWUL -> "RIYADH (AST)"
        ExchangeKind.CRYPTO_24X7 -> "UTC • 24/7"
        ExchangeKind.FX_24X5 -> "UTC • FX 24/5"
        ExchangeKind.EU_GENERAL -> profile.displayName.uppercase(Locale.US)
    }

    fun evaluateSession(profile: ExchangeProfile, nowMillis: Long): SessionStatus {
        val zone = ZoneId.of(profile.zoneId)
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        return when (profile.kind) {
            ExchangeKind.US_23X5 -> evalUs23x5(now)
            ExchangeKind.DE_XETR -> evalGermanXetr(now)
            ExchangeKind.DE_XFRA -> evalGermanXfra(now)
            ExchangeKind.PL_GPW -> evalWeekdayWindow(
                now, LocalTime.of(8, 30), LocalTime.of(9, 0), LocalTime.of(17, 0), LocalTime.of(17, 5), "GPW"
            )
            ExchangeKind.EU_GENERAL -> evalWeekdayWindow(
                now, LocalTime.of(8, 0), LocalTime.of(9, 0), LocalTime.of(17, 30), LocalTime.of(17, 35), profile.code
            )
            ExchangeKind.JP_TSE -> evalWeekdayWindow(
                now, LocalTime.of(8, 0), LocalTime.of(9, 0), LocalTime.of(15, 30), LocalTime.of(15, 30), "TSE"
            )
            ExchangeKind.KR_KRX -> evalWeekdayWindow(
                now, LocalTime.of(8, 30), LocalTime.of(9, 0), LocalTime.of(15, 30), LocalTime.of(15, 30), "KRX"
            )
            ExchangeKind.SA_TADAWUL -> evalTadawul(now)
            ExchangeKind.CRYPTO_24X7 -> SessionStatus(
                phaseLabel = "24/7 LIVE",
                detailText = "Continuous market • 1D reset 00:00 UTC",
                countdownText = formatDuration(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(zone))),
                tone = SessionTone.OPEN,
                isTradingActive = true
            )
            ExchangeKind.FX_24X5 -> evalFx24x5(now)
        }
    }

    private fun evalUs23x5(now: ZonedDateTime): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        val pre = LocalTime.of(4, 0)
        val regOpen = LocalTime.of(9, 30)
        val regClose = LocalTime.of(16, 0)
        val afterClose = LocalTime.of(20, 0)
        val queueStart = LocalTime.of(20, 55)
        val nightOpen = LocalTime.of(21, 0)

        if (day == DayOfWeek.SATURDAY ||
            (day == DayOfWeek.FRIDAY && !t.isBefore(afterClose)) ||
            (day == DayOfWeek.SUNDAY && t.isBefore(queueStart))
        ) {
            val daysToSun = when (day) {
                DayOfWeek.FRIDAY -> 2L
                DayOfWeek.SATURDAY -> 1L
                else -> 0L
            }
            val next = now.toLocalDate().plusDays(daysToSun).atTime(nightOpen).atZone(now.zone)
            val d = Duration.between(now, next)
            return SessionStatus(
                phaseLabel = "CLOSED",
                detailText = "Weekend • 23/5 opens Sun 21:00 ET",
                countdownText = formatDuration(d),
                tone = SessionTone.CLOSED,
                isTradingActive = false
            )
        }

        if (day == DayOfWeek.SUNDAY) {
            return if (t.isBefore(nightOpen)) {
                val d = Duration.between(t, nightOpen)
                SessionStatus("EDGX QUEUE", "Order queue before 23/5 open", formatDuration(d), SessionTone.EXTENDED, false)
            } else {
                val next = now.toLocalDate().plusDays(1).atTime(pre).atZone(now.zone)
                SessionStatus("OVERNIGHT", "23/5 overnight • Pre-Market 04:00 ET", formatDuration(Duration.between(now, next)), SessionTone.OVERNIGHT, true)
            }
        }

        return when {
            t.isBefore(pre) -> {
                val d = Duration.between(t, pre)
                SessionStatus("OVERNIGHT", "23/5 overnight • Pre-Market 04:00 ET", formatDuration(d), SessionTone.OVERNIGHT, true)
            }
            t.isBefore(regOpen) -> {
                val d = Duration.between(t, regOpen)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("PRE-MARKET", "Regular session opens 09:30 ET", formatDuration(d), SessionTone.EXTENDED, true, tk, ts)
            }
            t.isBefore(regClose) -> {
                val d = Duration.between(t, regClose)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.CLOSE)
                SessionStatus("REGULAR", "Regular session closes 16:00 ET", formatDuration(d), SessionTone.OPEN, true, tk, ts)
            }
            t.isBefore(afterClose) -> {
                val d = Duration.between(t, afterClose)
                val desc = if (day == DayOfWeek.FRIDAY) "Week closes at 20:00 ET" else "After-Hours ends • pause 20:00 ET"
                SessionStatus("AFTER-HOURS", desc, formatDuration(d), SessionTone.EXTENDED, true)
            }
            t.isBefore(queueStart) -> {
                val d = Duration.between(t, nightOpen)
                SessionStatus("BREAK", "Daily pause • 23/5 resumes 21:00 ET", formatDuration(d), SessionTone.CLOSED, false)
            }
            t.isBefore(nightOpen) -> {
                val d = Duration.between(t, nightOpen)
                SessionStatus("EDGX QUEUE", "Order queue before 23/5 open", formatDuration(d), SessionTone.EXTENDED, false)
            }
            else -> {
                val next = now.toLocalDate().plusDays(1).atTime(pre).atZone(now.zone)
                SessionStatus("OVERNIGHT", "23/5 overnight (T+1) • 04:00 ET", formatDuration(Duration.between(now, next)), SessionTone.OVERNIGHT, true)
            }
        }
    }

    private fun evalGermanXetr(now: ZonedDateTime): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        val earlyStart = LocalTime.of(8, 0)
        val regStart = LocalTime.of(9, 0)
        val regEnd = LocalTime.of(17, 30)
        val lateEnd = LocalTime.of(22, 0)

        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            val days = if (day == DayOfWeek.SATURDAY) 2L else 1L
            val next = now.toLocalDate().plusDays(days).atTime(earlyStart).atZone(now.zone)
            return SessionStatus("CLOSED", "Weekend • Retail Early Mon 08:00 CET", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
        }

        return when {
            t.isBefore(earlyStart) -> {
                SessionStatus("CLOSED", "Retail Early 08:00 • Xetra 09:00", formatDuration(Duration.between(t, earlyStart)), SessionTone.CLOSED, false)
            }
            t.isBefore(regStart) -> {
                val d = Duration.between(t, regStart)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("RETAIL EARLY", "Early Xetra • regular opens 09:00", formatDuration(d), SessionTone.EXTENDED, true, tk, ts)
            }
            t.isBefore(regEnd) -> {
                val d = Duration.between(t, regEnd)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.CLOSE)
                SessionStatus("REGULAR", "Xetra main session • closes 17:30", formatDuration(d), SessionTone.OPEN, true, tk, ts)
            }
            t.isBefore(lateEnd) -> {
                SessionStatus("RETAIL LATE", "Late Xetra • closes 22:00", formatDuration(Duration.between(t, lateEnd)), SessionTone.EXTENDED, true)
            }
            else -> {
                val days = if (day == DayOfWeek.FRIDAY) 3L else 1L
                val next = now.toLocalDate().plusDays(days).atTime(earlyStart).atZone(now.zone)
                SessionStatus("CLOSED", "Next Retail Early 08:00 CET", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
            }
        }
    }

    private fun evalGermanXfra(now: ZonedDateTime): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        val open = LocalTime.of(8, 0)
        val close = LocalTime.of(22, 0)
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            val days = if (day == DayOfWeek.SATURDAY) 2L else 1L
            val next = now.toLocalDate().plusDays(days).atTime(open).atZone(now.zone)
            return SessionStatus("CLOSED", "Weekend • Frankfurt opens Mon 08:00", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
        }
        return when {
            t.isBefore(open) -> {
                val d = Duration.between(t, open)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("CLOSED", "Frankfurt opens 08:00 CET", formatDuration(d), SessionTone.CLOSED, false, tk, ts)
            }
            t.isBefore(close) -> {
                val d = Duration.between(t, close)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.CLOSE)
                SessionStatus("REGULAR", "Frankfurt continuous • closes 22:00", formatDuration(d), SessionTone.OPEN, true, tk, ts)
            }
            else -> {
                val days = if (day == DayOfWeek.FRIDAY) 3L else 1L
                val next = now.toLocalDate().plusDays(days).atTime(open).atZone(now.zone)
                SessionStatus("CLOSED", "Next Frankfurt open 08:00 CET", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
            }
        }
    }

    private fun evalWeekdayWindow(
        now: ZonedDateTime,
        preOpen: LocalTime,
        regOpen: LocalTime,
        regClose: LocalTime,
        postClose: LocalTime,
        label: String
    ): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            val days = if (day == DayOfWeek.SATURDAY) 2L else 1L
            val next = now.toLocalDate().plusDays(days).atTime(regOpen).atZone(now.zone)
            return SessionStatus("CLOSED", "Weekend • $label opens Mon ${regOpen.format(HHMM)}", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
        }
        return when {
            t.isBefore(preOpen) -> {
                val d = Duration.between(t, regOpen)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("CLOSED", "$label opens ${regOpen.format(HHMM)}", formatDuration(d), SessionTone.CLOSED, false, tk, ts)
            }
            t.isBefore(regOpen) -> {
                val d = Duration.between(t, regOpen)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("PRE-MARKET", "Pre-open $label (${regOpen.format(HHMM)})", formatDuration(d), SessionTone.EXTENDED, false, tk, ts)
            }
            t.isBefore(regClose) -> {
                val d = Duration.between(t, regClose)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.CLOSE)
                SessionStatus("REGULAR", "$label session • closes ${regClose.format(HHMM)}", formatDuration(d), SessionTone.OPEN, true, tk, ts)
            }
            t.isBefore(postClose) -> SessionStatus("CLOSING", "Closing auction ends ${postClose.format(HHMM)}", formatDuration(Duration.between(t, postClose)), SessionTone.EXTENDED, true)
            else -> {
                val days = if (day == DayOfWeek.FRIDAY) 3L else 1L
                val next = now.toLocalDate().plusDays(days).atTime(regOpen).atZone(now.zone)
                SessionStatus("CLOSED", "Next $label open ${regOpen.format(HHMM)}", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
            }
        }
    }

    // Saudi Tadawul trades Sunday - Thursday, 10:00 - 15:00 AST
    private fun evalTadawul(now: ZonedDateTime): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        val open = LocalTime.of(10, 0)
        val close = LocalTime.of(15, 0)
        if (day == DayOfWeek.FRIDAY || day == DayOfWeek.SATURDAY) {
            val days = if (day == DayOfWeek.FRIDAY) 2L else 1L
            val next = now.toLocalDate().plusDays(days).atTime(open).atZone(now.zone)
            return SessionStatus("CLOSED", "Weekend (SA) • opens Sun 10:00 AST", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
        }
        return when {
            t.isBefore(open) -> {
                val d = Duration.between(t, open)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.START)
                SessionStatus("CLOSED", "Tadawul opens 10:00 AST", formatDuration(d), SessionTone.CLOSED, false, tk, ts)
            }
            t.isBefore(close) -> {
                val d = Duration.between(t, close)
                val (tk, ts) = transitionWindow(d, SessionTransitionKind.CLOSE)
                SessionStatus("REGULAR", "Tadawul session • closes 15:00 AST", formatDuration(d), SessionTone.OPEN, true, tk, ts)
            }
            else -> {
                val days = if (day == DayOfWeek.THURSDAY) 3L else 1L
                val next = now.toLocalDate().plusDays(days).atTime(open).atZone(now.zone)
                SessionStatus("CLOSED", "Next Tadawul open 10:00 AST", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
            }
        }
    }

    private fun transitionWindow(
        d: Duration,
        kind: SessionTransitionKind
    ): Pair<SessionTransitionKind?, Int> {
        val ms = d.toMillis()
        return if (ms in 1L..10_000L) {
            kind to ((ms + 999L) / 1000L).toInt().coerceIn(1, 10)
        } else {
            null to 0
        }
    }

    private fun evalFx24x5(now: ZonedDateTime): SessionStatus {
        val day = now.dayOfWeek
        val t = now.toLocalTime()
        val sunOpen = LocalTime.of(22, 0)
        val friClose = LocalTime.of(22, 0)
        if (day == DayOfWeek.SATURDAY ||
            (day == DayOfWeek.FRIDAY && !t.isBefore(friClose)) ||
            (day == DayOfWeek.SUNDAY && t.isBefore(sunOpen))
        ) {
            val days = when (day) {
                DayOfWeek.FRIDAY -> 2L
                DayOfWeek.SATURDAY -> 1L
                else -> 0L
            }
            val next = now.toLocalDate().plusDays(days).atTime(sunOpen).atZone(now.zone)
            return SessionStatus("CLOSED", "Weekend FX • opens Sun 22:00 UTC", formatDuration(Duration.between(now, next)), SessionTone.CLOSED, false)
        }
        val nextReset = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        return SessionStatus("FX OPEN", "FX market 24/5", formatDuration(Duration.between(now, nextReset)), SessionTone.OPEN, true)
    }

    /**
     * Computes candle countdown strictly aligned to the exchange's session open
     * in its local timezone (DST-safe) using NTP-synchronized epoch milliseconds.
     */
    fun evaluateCandleProgress(
        profile: ExchangeProfile,
        timeframe: CandleTimeframe,
        nowMillis: Long,
        candleEnabled: Boolean = true
    ): CandleProgress {
        val zone = ZoneId.of(profile.zoneId)
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val session = evaluateSession(profile, nowMillis)

        // Anchor to actual session open in exchange local time (crucial for US 09:30 ET!)
        val anchorSpec: Triple<LocalTime, LocalTime, String> = when (profile.kind) {
            ExchangeKind.US_23X5 -> when (session.phaseLabel) {
                "PRE-MARKET" -> Triple(LocalTime.of(4, 0), LocalTime.of(9, 30), "04:00 ET")
                "REGULAR" -> Triple(LocalTime.of(9, 30), LocalTime.of(16, 0), "09:30 ET")
                "AFTER-HOURS" -> Triple(LocalTime.of(16, 0), LocalTime.of(20, 0), "16:00 ET")
                "OVERNIGHT" -> Triple(LocalTime.of(21, 0), LocalTime.of(4, 0), "21:00 ET")
                else -> Triple(LocalTime.of(9, 30), LocalTime.of(16, 0), "09:30 ET")
            }
            ExchangeKind.DE_XETR -> when (session.phaseLabel) {
                "RETAIL EARLY" -> Triple(LocalTime.of(8, 0), LocalTime.of(9, 0), "08:00 CET")
                "RETAIL LATE" -> Triple(LocalTime.of(17, 30), LocalTime.of(22, 0), "17:30 CET")
                else -> Triple(LocalTime.of(9, 0), LocalTime.of(17, 30), "09:00 CET")
            }
            ExchangeKind.DE_XFRA -> Triple(LocalTime.of(8, 0), LocalTime.of(22, 0), "08:00 CET")
            ExchangeKind.PL_GPW -> Triple(LocalTime.of(9, 0), LocalTime.of(17, 0), "09:00 CET")
            ExchangeKind.EU_GENERAL -> Triple(LocalTime.of(9, 0), LocalTime.of(17, 30), "09:00")
            ExchangeKind.JP_TSE -> Triple(LocalTime.of(9, 0), LocalTime.of(15, 30), "09:00 JST")
            ExchangeKind.KR_KRX -> Triple(LocalTime.of(9, 0), LocalTime.of(15, 30), "09:00 KST")
            ExchangeKind.SA_TADAWUL -> Triple(LocalTime.of(10, 0), LocalTime.of(15, 0), "10:00 AST")
            ExchangeKind.CRYPTO_24X7, ExchangeKind.FX_24X5 -> Triple(LocalTime.MIDNIGHT, LocalTime.of(23, 59, 59), "00:00 UTC")
        }

        val (anchorTime, endTime, anchorLabel) = anchorSpec
        val anchorDate = if (profile.kind == ExchangeKind.US_23X5 &&
            session.phaseLabel == "OVERNIGHT" &&
            now.toLocalTime().isBefore(LocalTime.of(4, 0))
        ) {
            now.toLocalDate().minusDays(1)
        } else {
            now.toLocalDate()
        }

        val anchorZdt = anchorDate.atTime(anchorTime).atZone(zone)
        var sessionEndZdt = anchorDate.atTime(endTime).atZone(zone)
        if (!sessionEndZdt.isAfter(anchorZdt)) {
            sessionEndZdt = sessionEndZdt.plusDays(1)
        }

        val tfSeconds = timeframe.minutes * 60L
        val sessionActiveNow = session.isTradingActive || profile.kind == ExchangeKind.CRYPTO_24X7

        // If user hit STOP explicitly -> freeze candle cleanly
        if (!candleEnabled) {
            val sessionSecs = Duration.between(anchorZdt, sessionEndZdt).seconds.coerceAtLeast(tfSeconds)
            val totalCandles = ((sessionSecs + tfSeconds - 1L) / tfSeconds).toInt().coerceAtLeast(1)
            return CandleProgress(
                timeframe = timeframe,
                elapsedSeconds = 0L,
                totalSeconds = tfSeconds,
                remainingSeconds = 0L,
                progressFraction = 0f,
                windowStartText = anchorTime.format(HHMM),
                windowEndText = endTime.format(HHMM),
                isSessionActive = false,
                anchorDescription = "Stopped • $anchorLabel",
                remainingCandles = totalCandles,
                totalCandles = totalCandles,
                isPreviewMode = false,
                sessionPhaseTag = "STOP",
                candleKey = 0L
            )
        }

        // If exchange is CLOSED and candleEnabled == true -> run synced clock so user can watch & hear chimes
        if (!sessionActiveNow) {
            val dayStart = now.toLocalDate().atStartOfDay(zone)
            val dayEnd = dayStart.plusDays(1)
            val daySecs = Duration.between(dayStart, dayEnd).seconds.coerceAtLeast(1L)
            val sinceMidnight = Duration.between(dayStart, now).seconds.coerceAtLeast(0L)
            val totalCandles = ((daySecs + tfSeconds - 1L) / tfSeconds).toInt().coerceAtLeast(1)
            val candleIdx = (sinceMidnight / tfSeconds).toInt().coerceIn(0, totalCandles - 1)
            val remainingCandles = (totalCandles - candleIdx).coerceIn(1, totalCandles)

            val windowStart = dayStart.plusSeconds(candleIdx.toLong() * tfSeconds)
            val windowEnd = windowStart.plusSeconds(tfSeconds).let { if (it.isAfter(dayEnd)) dayEnd else it }
            val total = Duration.between(windowStart, windowEnd).seconds.coerceAtLeast(1L)
            val elapsed = Duration.between(windowStart, now).seconds.coerceIn(0L, total)
            val remaining = (total - elapsed).coerceAtLeast(0L)

            return CandleProgress(
                timeframe = timeframe,
                elapsedSeconds = elapsed,
                totalSeconds = total,
                remainingSeconds = remaining,
                progressFraction = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                windowStartText = windowStart.format(HHMM),
                windowEndText = windowEnd.format(HHMM),
                isSessionActive = true,
                anchorDescription = zone.id.substringAfter('/'),
                remainingCandles = remainingCandles,
                totalCandles = totalCandles,
                isPreviewMode = true,
                sessionPhaseTag = "",
                candleKey = windowStart.toEpochSecond()
            )
        }

        val sessionTotalSecs = if (profile.kind == ExchangeKind.CRYPTO_24X7 || profile.kind == ExchangeKind.FX_24X5) {
            86_400L
        } else {
            Duration.between(anchorZdt, sessionEndZdt).seconds.coerceAtLeast(1L)
        }
        val totalCandles = ((sessionTotalSecs + tfSeconds - 1L) / tfSeconds).toInt().coerceAtLeast(1)

        if (timeframe == CandleTimeframe.D1 && profile.kind != ExchangeKind.CRYPTO_24X7 && profile.kind != ExchangeKind.FX_24X5) {
            val elapsed = Duration.between(anchorZdt, now).seconds.coerceIn(0L, sessionTotalSecs)
            val remaining = (sessionTotalSecs - elapsed).coerceAtLeast(0L)
            return CandleProgress(
                timeframe = timeframe,
                elapsedSeconds = elapsed,
                totalSeconds = sessionTotalSecs,
                remainingSeconds = remaining,
                progressFraction = (elapsed.toFloat() / sessionTotalSecs.toFloat()).coerceIn(0f, 1f),
                windowStartText = anchorZdt.format(HHMM),
                windowEndText = sessionEndZdt.format(HHMM),
                isSessionActive = true,
                anchorDescription = "Session $anchorLabel → ${sessionEndZdt.format(HHMM)}",
                remainingCandles = 1,
                totalCandles = 1,
                isPreviewMode = false,
                sessionPhaseTag = session.phaseLabel,
                candleKey = anchorZdt.toEpochSecond()
            )
        }

        val sinceAnchor = Duration.between(anchorZdt, now).seconds.coerceAtLeast(0L)
        val candleIndex = (sinceAnchor / tfSeconds).toInt().coerceIn(0, totalCandles - 1)
        val remainingCandles = (totalCandles - candleIndex).coerceIn(1, totalCandles)

        val windowStart = anchorZdt.plusSeconds(candleIndex.toLong() * tfSeconds)
        var windowEnd = windowStart.plusSeconds(tfSeconds)

        // Clamp candle end to session close so final bar (e.g. 15:30-16:00 ET on 1H!) matches the real exchange close
        if (profile.kind != ExchangeKind.CRYPTO_24X7 && profile.kind != ExchangeKind.FX_24X5 && windowEnd.isAfter(sessionEndZdt)) {
            windowEnd = sessionEndZdt
        }

        val total = Duration.between(windowStart, windowEnd).seconds.coerceAtLeast(1L)
        val elapsed = Duration.between(windowStart, now).seconds.coerceIn(0L, total)
        val remaining = (total - elapsed).coerceAtLeast(0L)

        return CandleProgress(
            timeframe = timeframe,
            elapsedSeconds = elapsed,
            totalSeconds = total,
            remainingSeconds = remaining,
            progressFraction = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f),
            windowStartText = windowStart.format(HHMM),
            windowEndText = windowEnd.format(HHMM),
            isSessionActive = true,
            anchorDescription = "Start $anchorLabel (${zone.id.substringAfter('/')})",
            remainingCandles = remainingCandles,
            totalCandles = totalCandles,
            isPreviewMode = false,
            sessionPhaseTag = session.phaseLabel,
            candleKey = windowStart.toEpochSecond()
        )
    }

    fun formatDuration(d: Duration): String {
        val totalSec = d.seconds.coerceAtLeast(0L)
        val days = totalSec / 86400L
        val hours = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            days > 0L -> "${days}d ${hours}h ${mins}m"
            hours > 0L -> String.format(Locale.US, "%dh %02dm %02ds", hours, mins, secs)
            else -> String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatCandleCountdown(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val sec = s % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        } else {
            String.format(Locale.US, "%02d:%02d", m, sec)
        }
    }
}

/**
 * Three-tier AudioTrack chime synthesizer with clear intensity gradation:
 * - 50% (half-candle): weakest soft tick (560 Hz, 45 ms, gain 0.22)
 * - 90% (10% remaining / red zone entry): medium warning cue (820 Hz, 70 ms, gain 0.52)
 * - 100% (end of candle): strongest chime (unchanged: 920 Hz on 1m, double 1650->1950 Hz on 5m/1H/1D or every 5th bar)
 */
object CandleSoundPlayer {
    @Volatile
    private var lastHalfKey = ""

    @Volatile
    private var lastTenPctKey = ""

    @Volatile
    private var lastEndKey = ""

    fun playHalfCandle(candleId: String, isMuted: Boolean) {
        if (isMuted || candleId.isBlank() || lastHalfKey == candleId) return
        lastHalfKey = candleId
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                playTone(freq = 560.0, durationMs = 45, gain = 0.22)
            }
        }
    }

    fun playTenPercentWarning(candleId: String, isMuted: Boolean) {
        if (isMuted || candleId.isBlank() || lastTenPctKey == candleId) return
        lastTenPctKey = candleId
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                playTone(freq = 820.0, durationMs = 70, gain = 0.52)
            }
        }
    }

    fun playEndCandle(candleId: String, isStrongDouble: Boolean, isMuted: Boolean) {
        if (isMuted || candleId.isBlank() || lastEndKey == candleId) return
        lastEndKey = candleId
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                if (isStrongDouble) {
                    playTone(freq = 1650.0, durationMs = 110, gain = 1.0)
                    delay(45)
                    playTone(freq = 1950.0, durationMs = 140, gain = 1.0)
                } else {
                    playTone(freq = 920.0, durationMs = 100, gain = 0.95)
                }
            }
        }
    }

    private fun playTone(freq: Double, durationMs: Int, gain: Double) {
        val sampleRate = 44100
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val fundamental = sin(2.0 * Math.PI * freq * t)
            val harmonic = 0.35 * sin(2.0 * Math.PI * (freq * 2.0) * t)
            val raw = ((fundamental + harmonic) / 1.35).coerceIn(-1.0, 1.0)
            val attackSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)
            val envelope = if (i < attackSamples) {
                i.toDouble() / attackSamples
            } else {
                1.0 - ((i - attackSamples).toDouble() / (numSamples - attackSamples).coerceAtLeast(1))
            }
            buffer[i] = (raw * envelope * Short.MAX_VALUE * gain).toInt().toShort()
        }

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        audioTrack.write(buffer, 0, buffer.size)
        audioTrack.play()
        Thread.sleep(durationMs.toLong() + 25L)
        audioTrack.stop()
        audioTrack.release()
    }
}
