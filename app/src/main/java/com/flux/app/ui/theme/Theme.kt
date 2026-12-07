package com.flux.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.flux.app.R
import kotlin.math.roundToLong

fun hex(v: Long, alpha: Float = 1f): Color = Color(0xFF000000L or v).copy(alpha = alpha)

/** Linear blend of two 0xRRGGBB colours (same as iOS blendHex). */
fun blendHex(a: Long, b: Long, t: Double): Long {
    fun ch(v: Long, s: Int) = ((v shr s) and 0xFF).toDouble()
    fun mix(s: Int) = (ch(a, s) * (1 - t) + ch(b, s) * t).roundToLong().coerceIn(0, 255)
    return (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
}

enum class AppearanceMode(val key: String) { System("appearance_system"), Light("appearance_light"), Dark("appearance_dark") }

enum class Accent(val hex: Long, val hex2: Long) {
    Blue(0x3B82F6, 0x2563EB), Violet(0x8B5CF6, 0x7C3AED), Green(0x22C55E, 0x16A34A),
    Orange(0xF97316, 0xEA580C), Pink(0xEC4899, 0xDB2777), Teal(0x14B8A6, 0x0D9488), Red(0xEF4444, 0xDC2626);
    val color: Color get() = hex(hex)
}

enum class Wallpaper(val key: String) {
    Classic("wallpaper_classic"), Green("wallpaper_green"), Purple("wallpaper_purple"),
    Sunset("wallpaper_sunset"), Ocean("wallpaper_ocean"), Graphite("wallpaper_graphite");

    /** [base, spot1, spot2, spot3] - identical to the iOS presets. */
    fun hexes(dark: Boolean, accent: Accent): List<Long> = when (this) {
        Classic -> if (dark) listOf(0x0E1621, blendHex(accent.hex, 0x0E1621, 0.72), blendHex(accent.hex2, 0x0E1621, 0.80), 0x1B2636)
        else listOf(0xDDE6EF, blendHex(accent.hex, 0xFFFFFF, 0.72), blendHex(accent.hex2, 0xEEF2F7, 0.80), 0xC9D7E6)
        Green -> if (dark) listOf(0x0A1F17, 0x14532D, 0x0F3D2E, 0x1F5A40) else listOf(0xE1F3E7, 0xB6E2C4, 0xD3F0DB, 0x9FD6B2)
        Purple -> if (dark) listOf(0x140F26, 0x3B1F6E, 0x2A1650, 0x52206A) else listOf(0xEEE8FA, 0xD5C7F4, 0xE7DAF7, 0xC7B2EF)
        Sunset -> if (dark) listOf(0x1F1018, 0x6B2A3A, 0x7A3B1E, 0x45194A) else listOf(0xFDEDE3, 0xF8C6B2, 0xF5B2C2, 0xFAD6A2)
        Ocean -> if (dark) listOf(0x081A26, 0x0E4A6B, 0x0B3550, 0x0F6070) else listOf(0xE0F2F8, 0xB2DEEE, 0xC8EAF5, 0x9FD4E4)
        Graphite -> if (dark) listOf(0x111317, 0x2B3038, 0x1D2127, 0x373D46) else listOf(0xECEEF1, 0xD6DAE0, 0xE3E6EA, 0xC9CED6)
    }
}

/** Same values as the iOS Palette (Core/Design/Palette.swift). */
@Immutable
data class Palette(
    val isLight: Boolean,
    val accentChoice: Accent,
    val bg: Color, val surface: Color, val surface2: Color, val border: Color,
    val text: Color, val muted: Color, val accent: Color, val accent2: Color,
    val card: Color, val chatBackground: Color, val wall: List<Color>,
    val bubbleOut: Color, val bubbleIn: Color, val bubbleOutText: Color,
    val timeOut: Color, val timeIn: Color, val readTick: Color,
    val glassRim: Color, val glassFill: Color,
    val danger: Color = hex(0xEF4444), val success: Color = hex(0x22C55E),
) {
    companion object {
        fun make(dark: Boolean, accent: Accent, wallpaper: Wallpaper): Palette {
            val walls = wallpaper.hexes(dark, accent).map { hex(it) }
            return if (dark) Palette(
                isLight = false, accentChoice = accent,
                bg = hex(0x0F172A), surface = hex(0x1E293B), surface2 = hex(0x0B1220), border = hex(0x334155),
                text = hex(0xFFFFFF), muted = hex(0x94A3B8), accent = hex(accent.hex), accent2 = hex(accent.hex2),
                card = hex(0x1A2436), chatBackground = walls[0], wall = walls,
                bubbleOut = hex(blendHex(accent.hex, 0x0F172A, 0.42)), bubbleIn = hex(0x1C2736), bubbleOutText = Color.White,
                timeOut = Color.White.copy(alpha = 0.62f), timeIn = hex(0x8B9AAA), readTick = hex(blendHex(accent.hex, 0xFFFFFF, 0.55)),
                glassRim = Color.White.copy(alpha = 0.14f), glassFill = hex(0x0F172A, 0.55f),
            ) else Palette(
                isLight = true, accentChoice = accent,
                bg = hex(0xF2F4F8), surface = hex(0xFFFFFF), surface2 = hex(0xFFFFFF), border = hex(0xE2E8F0),
                text = hex(0x0F172A), muted = hex(0x64748B), accent = hex(accent.hex), accent2 = hex(accent.hex2),
                card = hex(0xFFFFFF), chatBackground = walls[0], wall = walls,
                bubbleOut = hex(blendHex(accent.hex, 0xFFFFFF, 0.80)), bubbleIn = hex(0xFFFFFF), bubbleOutText = hex(0x0F172A),
                timeOut = hex(blendHex(accent.hex2, 0x475569, 0.45)), timeIn = hex(0x8B9AAA), readTick = hex(accent.hex2),
                glassRim = Color.White.copy(alpha = 0.75f), glassFill = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

val LocalPalette = staticCompositionLocalOf { Palette.make(true, Accent.Blue, Wallpaper.Classic) }

val Roboto = FontFamily(
    Font(R.font.roboto_light, FontWeight.Light),
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

fun rob(size: Float, weight: FontWeight = FontWeight.Normal): TextStyle =
    TextStyle(fontFamily = Roboto, fontSize = size.sp, fontWeight = weight)

object Brand {
    val gold = hex(0xFACC15)
    val goldInk = hex(0x0B1220)
    val authTop = hex(0x0088CC)
    val authBottom = hex(0x00BCD4)
    val logo = listOf(hex(0x38BDF8), hex(0x7C3AED), hex(0xF97316))
}
