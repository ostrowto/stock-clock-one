package com.example.stockclockone

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * High-contrast Federal Standard Safety / Highway / Coast Guard Blue palette requested by user:
 * #00477e, #0f4267 (Handicap Blue), #004472 (DoT Highway Blue), #0067a7 (OSHA Safety Blue),
 * #3b6ba5 (Post Office Light Blue), #09568d (OSHA Safety Blue ANA 501), #557792,
 * #2c5da3 (Bright Blue), #006088, #547495 (Clear Blue), #0065b1 (Blue 85285),
 * #0073ad (Coast Guard Blue), #0090c7, #4a808f (Light Blue), #47add5, #8eb1d6
 */
object ScoColors {
    // High-contrast crisp foreground whites/pale blues on deep blue cards
    val Cream = Color(0xFFF6FBFF)       // Primary crisp white-blue text/prices/clocks
    val CreamSoft = Color(0xFFD6E9FA)   // Secondary bright ice-blue text
    val CreamMuted = Color(0xFF8EB1D6)  // FS 15450 pale sky blue — readable muted labels

    // Vivid cyan/teal highlights from user's palette
    val Teal = Color(0xFF0090C7)        // FS 15187 vivid cyan-blue (borders, progress bar)
    val TealDark = Color(0xFF006088)    // FS 15125 deep teal-blue (badge & volume end)
    val TealLight = Color(0xFF47ADD5)   // FS 15200 crisp sky cyan (section headers, anchors)
    val LightBlue = Color(0xFF4A808F)   // FS 15193 Light Blue

    // Primary structural blues from user's palette
    val Navy = Color(0xFF00477E)        // User primary deep blue (#00477e)
    val NavyDeep = Color(0xFF004472)    // FS 15090 DoT Highway Blue (main backdrop)
    val NavyDarkest = Color(0xFF0F4267) // FS 15080 Handicap Blue (inner wells / gradient bottom)
    val NavyCard = Color(0xFF09568D)    // FS 15102 OSHA Safety Blue ANA 501 (card surface)
    val NavyBorder = Color(0xFF3B6BA5)  // FS 15095 Post Office Light Blue (card borders)
    val ClearBlue = Color(0xFF547495)   // FS 15177 Clear Blue
    val SteelBlue = Color(0xFF557792)   // FS 15107 Steel Blue

    // Punchy action / accent blues from user's palette
    val Indigo = Color(0xFF0067A7)      // FS 15092 OSHA Safety Blue (buttons / chips)
    val IndigoBright = Color(0xFF0065B1)// FS 15180 Blue 85285 (active TF / badges)
    val IndigoSoft = Color(0xFF2C5DA3)  // FS 15123 Bright Blue (volume box start)
    val CoastGuard = Color(0xFF0073AD)  // FS 15182 Coast Guard Blue (volume highlight / accents)

    // Crisp, vivid semantic gain / loss / extended colors that pop strongly on blue
    val Gain = Color(0xFF2CF59B)
    val GainBg = Color(0xFF074D43)
    val SelectedGreen = Color(0xFF34A853) // Requested active watchlist row glow
    val Loss = Color(0xFFFF6B78)
    val LossBg = Color(0xFF591F38)
    val Extended = Color(0xFFFFD452)
    val ExtendedBg = Color(0xFF474122)

    // Requested candle bar colors: yellow #FFCC00 -> red #E32934 in final 10%
    val CandleYellow = Color(0xFFFFCC00)
    val CandleRed = Color(0xFFE32934)
    val CandleDarkText = Color(0xFF00243F)
}

private val StockClockOneColorScheme = darkColorScheme(
    primary = ScoColors.IndigoBright,
    onPrimary = ScoColors.Cream,
    secondary = ScoColors.Teal,
    onSecondary = ScoColors.Cream,
    tertiary = ScoColors.TealLight,
    background = ScoColors.NavyDeep,
    onBackground = ScoColors.Cream,
    surface = ScoColors.NavyCard,
    onSurface = ScoColors.Cream,
    surfaceVariant = ScoColors.Navy,
    onSurfaceVariant = ScoColors.CreamMuted,
    outline = ScoColors.NavyBorder
)

@Composable
fun StockClockOneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StockClockOneColorScheme,
        content = content
    )
}
