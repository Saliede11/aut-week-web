package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BgLight = Color(0xFFF2F5F7)
val SurfaceLight = Color(0xFFFFFFFF)
val InkLight = Color(0xFF14202A)
val MutedLight = Color(0xFF5B6B78)
val LineLight = Color(0xFFD6DFE6)
val LineSoftLight = Color(0xFFE8EFF4)
val AccentLight = Color(0xFF0E6877)
val AccentInkLight = Color(0xFFFFFFFF)
val TodayLight = Color(0xFFE4F1F3)
val DangerLight = Color(0xFFB3261E)
val OkLight = Color(0xFF1F7A46)

val BgDark = Color(0xFF0D161C)
val SurfaceDark = Color(0xFF16222A)
val InkDark = Color(0xFFE5EDF2)
val MutedDark = Color(0xFF95A6B3)
val LineDark = Color(0xFF2A3A44)
val LineSoftDark = Color(0xFF223039)
val AccentDark = Color(0xFF52B6C6)
val AccentInkDark = Color(0xFF0A1A1F)
val TodayDark = Color(0xFF173039)
val DangerDark = Color(0xFFFF8A80)
val OkDark = Color(0xFF7FCB9B)

@Immutable
data class EventColors(
    val fg: Color,
    val bg: Color
)

@Immutable
data class AutColors(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val lineSoft: Color,
    val accent: Color,
    val accentInk: Color,
    val today: Color,
    val danger: Color,
    val ok: Color,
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
    ink = InkLight,
    muted = MutedLight,
    line = LineLight,
    lineSoft = LineSoftLight,
    accent = AccentLight,
    accentInk = AccentInkLight,
    today = TodayLight,
    danger = DangerLight,
    ok = OkLight,
    food = EventColors(Color(0xFFA64B08), Color(0xFFFBE7D4)),
    pool = EventColors(Color(0xFF0A62A6), Color(0xFFD8ECFA)),
    gym = EventColors(Color(0xFF5F35A8), Color(0xFFE9E1F8)),
    me = EventColors(Color(0xFF276B43), Color(0xFFDCF0E3)),
    book = EventColors(Color(0xFF7A5B00), Color(0xFFF8ECB8)),
    book5 = EventColors(Color(0xFFA8186A), Color(0xFFFADCEC)),
    late = EventColors(Color(0xFFB3261E), Color(0xFFFBE0DE)),
    asg = EventColors(Color(0xFF3F3FA8), Color(0xFFE3E3F8)),
    quiz = EventColors(Color(0xFF0F766E), Color(0xFFD5F0EC)),
    exam = EventColors(Color(0xFFB4123F), Color(0xFFFBDCE5)),
    cls = EventColors(Color(0xFF475569), Color(0xFFE5E9EF)),
    isDark = false
)

val DarkAutColors = AutColors(
    bg = BgDark,
    surface = SurfaceDark,
    ink = InkDark,
    muted = MutedDark,
    line = LineDark,
    lineSoft = LineSoftDark,
    accent = AccentDark,
    accentInk = AccentInkDark,
    today = TodayDark,
    danger = DangerDark,
    ok = OkDark,
    food = EventColors(Color(0xFFF2A86F), Color(0xFF3B2817)),
    pool = EventColors(Color(0xFF7BBCF0), Color(0xFF12304A)),
    gym = EventColors(Color(0xFFBBA0F2), Color(0xFF2A2045)),
    me = EventColors(Color(0xFF7FCB9B), Color(0xFF17362A)),
    book = EventColors(Color(0xFFE8C860), Color(0xFF3A3012)),
    book5 = EventColors(Color(0xFFF08CC4), Color(0xFF40172E)),
    late = EventColors(Color(0xFFFF8A80), Color(0xFF451C19)),
    asg = EventColors(Color(0xFFA5A5F5), Color(0xFF25254A)),
    quiz = EventColors(Color(0xFF6FD6C8), Color(0xFF123A36)),
    exam = EventColors(Color(0xFFFF8FAE), Color(0xFF4A1A28)),
    cls = EventColors(Color(0xFFB4C0CF), Color(0xFF263340)),
    isDark = true
)

val LocalAutColors = staticCompositionLocalOf { LightAutColors }

val LightColorScheme = lightColorScheme(
    primary = AccentLight,
    onPrimary = AccentInkLight,
    primaryContainer = TodayLight,
    onPrimaryContainer = AccentLight,
    secondary = MutedLight,
    onSecondary = Color.White,
    background = BgLight,
    onBackground = InkLight,
    surface = SurfaceLight,
    onSurface = InkLight,
    surfaceVariant = LineSoftLight,
    onSurfaceVariant = MutedLight,
    outline = LineLight,
    outlineVariant = LineSoftLight,
    error = DangerLight,
    onError = Color.White
)

val DarkColorScheme = darkColorScheme(
    primary = AccentDark,
    onPrimary = AccentInkDark,
    primaryContainer = TodayDark,
    onPrimaryContainer = AccentDark,
    secondary = MutedDark,
    onSecondary = BgDark,
    background = BgDark,
    onBackground = InkDark,
    surface = SurfaceDark,
    onSurface = InkDark,
    surfaceVariant = LineSoftDark,
    onSurfaceVariant = MutedDark,
    outline = LineDark,
    outlineVariant = LineSoftDark,
    error = DangerDark,
    onError = BgDark
)
