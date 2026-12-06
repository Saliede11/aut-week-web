package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BgLight = Color(0xFFF5F5FA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceElevLight = Color(0xFFEEEFF7)
val InkLight = Color(0xFF141522)
val MutedLight = Color(0xFF5D6278)
val LineLight = Color(0xFFDCDFEA)
val LineSoftLight = Color(0xFFEBECF4)
val AccentLight = Color(0xFF6D4AFF)
val AccentInkLight = Color(0xFFFFFFFF)
val AccentContainerLight = Color(0xFFEBE6FF)
val AccentBorderLight = Color(0xFF8B74F9)
val LavenderSoftLight = Color(0xFF7B5CFA)
val LavenderInkLight = Color(0xFFFFFFFF)
val TodayLight = Color(0xFFF0ECFF)
val DangerLight = Color(0xFFD92D52)
val OkLight = Color(0xFF0B8A56)
val OkBgLight = Color(0xFFE9FAF1)
val OkBgEndLight = Color(0xFFD6F4E5)
val OkBorderLight = Color(0xFF8EE0BA)

// Signature Obsidian Dark + Lavender + Emerald palette matching reference template
val BgDark = Color(0xFF0A0B10)
val SurfaceDark = Color(0xFF151620)
val SurfaceElevDark = Color(0xFF1C1E2B)
val InkDark = Color(0xFFF3F4F8)
val MutedDark = Color(0xFF8F94A8)
val LineDark = Color(0xFF282B3D)
val LineSoftDark = Color(0xFF1E2030)
val AccentDark = Color(0xFFA78BFA)
val AccentInkDark = Color(0xFF110D22)
val AccentContainerDark = Color(0xFF27214A)
val AccentBorderDark = Color(0xFF6E58D6)
val LavenderSoftDark = Color(0xFFB59EF8)
val LavenderInkDark = Color(0xFF120E24)
val TodayDark = Color(0xFF191830)
val DangerDark = Color(0xFFFB7185)
val OkDark = Color(0xFF34D399)
val OkBgDark = Color(0xFF0A261B)
val OkBgEndDark = Color(0xFF12412D)
val OkBorderDark = Color(0xFF1E6A47)

@Immutable
data class EventColors(
    val fg: Color,
    val bg: Color
)

@Immutable
data class AutColors(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val lineSoft: Color,
    val accent: Color,
    val accentInk: Color,
    val accentContainer: Color,
    val accentBorder: Color,
    val lavenderSoft: Color,
    val lavenderInk: Color,
    val today: Color,
    val danger: Color,
    val ok: Color,
    val okBg: Color,
    val okBgEnd: Color,
    val okBorder: Color,
    val food: EventColors,
    val pool: EventColors,
    val gym: EventColors,
    val me: EventColors,
    val book: EventColors,
    val book5: EventColors,
    val late: EventColors,
    val asg: EventColors,
    val quiz: EventColors,
    val exam: EventColors,
    val cls: EventColors,
    val isDark: Boolean
)

val LightAutColors = AutColors(
    bg = BgLight,
    surface = SurfaceLight,
    surfaceElevated = SurfaceElevLight,
    ink = InkLight,
    muted = MutedLight,
    line = LineLight,
    lineSoft = LineSoftLight,
    accent = AccentLight,
    accentInk = AccentInkLight,
    accentContainer = AccentContainerLight,
    accentBorder = AccentBorderLight,
    lavenderSoft = LavenderSoftLight,
    lavenderInk = LavenderInkLight,
    today = TodayLight,
    danger = DangerLight,
    ok = OkLight,
    okBg = OkBgLight,
    okBgEnd = OkBgEndLight,
    okBorder = OkBorderLight,
    food = EventColors(Color(0xFFB45309), Color(0xFFFEF0E1)),
    pool = EventColors(Color(0xFF0369A1), Color(0xFFE0F2FE)),
    gym = EventColors(Color(0xFF6D28D9), Color(0xFFEDE9FE)),
    me = EventColors(Color(0xFF047857), Color(0xFFD1FAE5)),
    book = EventColors(Color(0xFF92400E), Color(0xFFFEF3C7)),
    book5 = EventColors(Color(0xFFBE185D), Color(0xFFFCE7F3)),
    late = EventColors(Color(0xFFBE123C), Color(0xFFFFE4E6)),
    asg = EventColors(Color(0xFF4338CA), Color(0xFFE0E7FF)),
    quiz = EventColors(Color(0xFF0F766E), Color(0xFFCCFBF1)),
    exam = EventColors(Color(0xFF9F1239), Color(0xFFFFE4E6)),
    cls = EventColors(Color(0xFF475569), Color(0xFFE2E8F0)),
    isDark = false
)

val DarkAutColors = AutColors(
    bg = BgDark,
    surface = SurfaceDark,
    surfaceElevated = SurfaceElevDark,
    ink = InkDark,
    muted = MutedDark,
    line = LineDark,
    lineSoft = LineSoftDark,
    accent = AccentDark,
    accentInk = AccentInkDark,
    accentContainer = AccentContainerDark,
    accentBorder = AccentBorderDark,
    lavenderSoft = LavenderSoftDark,
    lavenderInk = LavenderInkDark,
    today = TodayDark,
    danger = DangerDark,
    ok = OkDark,
    okBg = OkBgDark,
    okBgEnd = OkBgEndDark,
    okBorder = OkBorderDark,
    food = EventColors(Color(0xFFFDBA74), Color(0xFF2B1D12)),
    pool = EventColors(Color(0xFF7DD3FC), Color(0xFF102638)),
    gym = EventColors(Color(0xFFC4B5FD), Color(0xFF241D3D)),
    me = EventColors(Color(0xFF34D399), Color(0xFF0E2C20)),
    book = EventColors(Color(0xFFFCD34D), Color(0xFF2B2310)),
    book5 = EventColors(Color(0xFFF472B6), Color(0xFF331628)),
    late = EventColors(Color(0xFFFB7185), Color(0xFF36151C)),
    asg = EventColors(Color(0xFFA5B4FC), Color(0xFF1E2042)),
    quiz = EventColors(Color(0xFF5EEAD4), Color(0xFF0F2D2C)),
    exam = EventColors(Color(0xFFFDA4AF), Color(0xFF381722)),
    cls = EventColors(Color(0xFFCBD5E1), Color(0xFF1F2432)),
    isDark = true
)

val LocalAutColors = staticCompositionLocalOf { DarkAutColors }

val LightColorScheme = lightColorScheme(
    primary = AccentLight,
    onPrimary = AccentInkLight,
    primaryContainer = AccentContainerLight,
    onPrimaryContainer = AccentLight,
    secondary = OkLight,
    onSecondary = Color.White,
    background = BgLight,
    onBackground = InkLight,
    surface = SurfaceLight,
    onSurface = InkLight,
    surfaceVariant = SurfaceElevLight,
    onSurfaceVariant = MutedLight,
    outline = LineLight,
    outlineVariant = LineSoftLight,
    error = DangerLight,
    onError = Color.White
)

val DarkColorScheme = darkColorScheme(
    primary = AccentDark,
    onPrimary = AccentInkDark,
    primaryContainer = AccentContainerDark,
    onPrimaryContainer = InkDark,
    secondary = OkDark,
    onSecondary = BgDark,
    background = BgDark,
    onBackground = InkDark,
    surface = SurfaceDark,
    onSurface = InkDark,
    surfaceVariant = SurfaceElevDark,
    onSurfaceVariant = MutedDark,
    outline = LineDark,
    outlineVariant = LineSoftDark,
    error = DangerDark,
    onError = BgDark
)
