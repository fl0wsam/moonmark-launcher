package dev.moonmark.launcher.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.moonmark.launcher.R
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import androidx.compose.ui.graphics.lerp

enum class LauncherThemeId(
    val displayName: String,
    val subtitle: String,
    val shortCode: String
) {
    OBSIDIAN_DOT("OBSIDIAN DOT", "Matte OLED + Signal Red", "OBS"),
    CHALK_DOT("CHALK DOT", "Chalk + Obsidian + Red", "CHK"),
    LCD_94("LCD '94", "Retro Green Organizer", "LCD"),
    AMBER_CRT("AMBER CRT", "Warm Phosphor Mono", "AMB"),
    PAPER_EINK("PAPER E-INK", "High-Contrast Ink", "INK"),
    TERMINAL("TERMINAL", "Phosphor Matrix Green", "TRM"),
    LUNAR_DARK("LUNAR DARK", "Orbital Flight Deck", "LNR"),
    LUNAR_CHALK("LUNAR CHALK", "Telemetry Chalk Light", "LCH")
}

object OrbitalStripeColors {
    val Blue = Color(0xFF2B5B8C)
    val Gold = Color(0xFFE5A93B)
    val Orange = Color(0xFFDC5E28)
    val Red = Color(0xFFC92A2A)
    val Stripe = listOf(Blue, Gold, Orange, Red)
}

enum class PixelFontChoice(
    val displayName: String,
    val subtitle: String,
    val sample: String
) {
    DOTO("DOTO MATRIX", "Precision round dot-matrix display", "13:42 // DOT"),
    DEPARTURE_MONO("DEPARTURE MONO", "Crisp lo-fi sci-fi pixel mono", "SYS.BOOT_OK"),
    SILKSCREEN("SILKSCREEN", "Ultra-sharp 8-bit bitmap UI", "APPS [A-Z]"),
    VT323("VT323 CRT", "Classic DEC terminal monospace", "READY > _")
}

@Immutable
data class LauncherPalette(
    val id: LauncherThemeId,
    val isDark: Boolean,
    val isRetroSquare: Boolean,
    val isLunarFlight: Boolean = false,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color = accent,
    val telemetryBlueText: Color = OrbitalStripeColors.Blue,
    val telemetryGoldText: Color = OrbitalStripeColors.Gold,
    val telemetryRedText: Color = OrbitalStripeColors.Red,
    val gridDot: Color,
    val cardCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val iconCornerRadius: Dp
)

@Immutable
data class LauncherFonts(
    val displayFamily: FontFamily,
    val bodyFamily: FontFamily,
    val displayChoice: PixelFontChoice,
    val bodyChoice: PixelFontChoice
)

fun paletteFor(
    id: LauncherThemeId,
    contrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD
): LauncherPalette {
    val base = basePaletteFor(id)
    return when (contrast) {
        DisplayContrastPreset.STANDARD -> base
        DisplayContrastPreset.SOFT -> base.copy(
            border = lerp(base.border, base.surface, 0.28f),
            borderStrong = lerp(base.borderStrong, base.surface, 0.16f),
            inkMuted = lerp(base.inkMuted, base.surface, 0.06f),
            gridDot = base.gridDot.copy(alpha = (base.gridDot.alpha * 0.65f).coerceIn(0.03f, 0.4f))
        )

        DisplayContrastPreset.CRISP -> base.copy(
            border = lerp(base.border, base.ink, 0.35f),
            borderStrong = base.ink,
            inkMuted = lerp(base.inkMuted, base.ink, 0.32f),
            gridDot = base.gridDot.copy(alpha = (base.gridDot.alpha * 1.45f).coerceIn(0.05f, 0.45f))
        )
    }
}

private fun basePaletteFor(id: LauncherThemeId): LauncherPalette = when (id) {
    LauncherThemeId.OBSIDIAN_DOT -> LauncherPalette(
        id = id,
        isDark = true,
        isRetroSquare = false,
        background = Color(0xFF080808),
        surface = Color(0xFF121212),
        surfaceElevated = Color(0xFF1C1C1C),
        border = Color(0xFF282828),
        borderStrong = Color(0xFF4A4A4A),
        ink = Color(0xFFF3F3F3),
        inkMuted = Color(0xFF969696),
        accent = Color(0xFFD71921),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFFFF5A5F),
        telemetryBlueText = Color(0xFF7CB4EE),
        telemetryGoldText = Color(0xFFF0BE59),
        telemetryRedText = Color(0xFFFF666B),
        gridDot = Color(0x18FFFFFF),
        cardCornerRadius = 18.dp,
        buttonCornerRadius = 999.dp,
        iconCornerRadius = 14.dp
    )

    LauncherThemeId.CHALK_DOT -> LauncherPalette(
        id = id,
        isDark = false,
        isRetroSquare = false,
        background = Color(0xFFF2F2EE),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE7E7E1),
        border = Color(0xFFD2D2CB),
        borderStrong = Color(0xFF222220),
        ink = Color(0xFF111111),
        inkMuted = Color(0xFF5A5A55),
        accent = Color(0xFFD71921),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFFB5121A),
        telemetryBlueText = Color(0xFF1F4B77),
        telemetryGoldText = Color(0xFF8C5B00),
        telemetryRedText = Color(0xFFA61B1B),
        gridDot = Color(0x14000000),
        cardCornerRadius = 18.dp,
        buttonCornerRadius = 999.dp,
        iconCornerRadius = 14.dp
    )

    LauncherThemeId.LCD_94 -> LauncherPalette(
        id = id,
        isDark = false,
        isRetroSquare = true,
        background = Color(0xFF9BAA86),
        surface = Color(0xFF91A17C),
        surfaceElevated = Color(0xFF85966F),
        border = Color(0xFF39482F),
        borderStrong = Color(0xFF1B2515),
        ink = Color(0xFF182212),
        inkMuted = Color(0xFF283420),
        accent = Color(0xFF182212),
        onAccent = Color(0xFFA7B792),
        accentText = Color(0xFF182212),
        telemetryBlueText = Color(0xFF182212),
        telemetryGoldText = Color(0xFF283420),
        telemetryRedText = Color(0xFF182212),
        gridDot = Color(0x1C182212),
        cardCornerRadius = 4.dp,
        buttonCornerRadius = 3.dp,
        iconCornerRadius = 3.dp
    )

    LauncherThemeId.AMBER_CRT -> LauncherPalette(
        id = id,
        isDark = true,
        isRetroSquare = true,
        background = Color(0xFF0E0902),
        surface = Color(0xFF170F03),
        surfaceElevated = Color(0xFF241705),
        border = Color(0xFF5A3B08),
        borderStrong = Color(0xFFFFB000),
        ink = Color(0xFFFFB000),
        inkMuted = Color(0xFFC28A1C),
        accent = Color(0xFFFFD05A),
        onAccent = Color(0xFF0E0902),
        accentText = Color(0xFFFFD05A),
        telemetryBlueText = Color(0xFFFFB000),
        telemetryGoldText = Color(0xFFFFD05A),
        telemetryRedText = Color(0xFFFF8F3D),
        gridDot = Color(0x1EFFB000),
        cardCornerRadius = 4.dp,
        buttonCornerRadius = 3.dp,
        iconCornerRadius = 3.dp
    )

    LauncherThemeId.PAPER_EINK -> LauncherPalette(
        id = id,
        isDark = false,
        isRetroSquare = true,
        background = Color(0xFFF6F3EB),
        surface = Color(0xFFF6F3EB),
        surfaceElevated = Color(0xFFE9E4D8),
        border = Color(0xFF2A2926),
        borderStrong = Color(0xFF111110),
        ink = Color(0xFF111110),
        inkMuted = Color(0xFF52504A),
        accent = Color(0xFF111110),
        onAccent = Color(0xFFF6F3EB),
        accentText = Color(0xFF111110),
        telemetryBlueText = Color(0xFF1F4B77),
        telemetryGoldText = Color(0xFF7D5200),
        telemetryRedText = Color(0xFF9E1C1C),
        gridDot = Color(0x14111110),
        cardCornerRadius = 2.dp,
        buttonCornerRadius = 2.dp,
        iconCornerRadius = 2.dp
    )

    LauncherThemeId.TERMINAL -> LauncherPalette(
        id = id,
        isDark = true,
        isRetroSquare = true,
        background = Color(0xFF050D07),
        surface = Color(0xFF09170D),
        surfaceElevated = Color(0xFF0F2616),
        border = Color(0xFF1B5A2D),
        borderStrong = Color(0xFF33FF66),
        ink = Color(0xFF33FF66),
        inkMuted = Color(0xFF35BF5D),
        accent = Color(0xFF79FF9C),
        onAccent = Color(0xFF050D07),
        accentText = Color(0xFF79FF9C),
        telemetryBlueText = Color(0xFF5CF289),
        telemetryGoldText = Color(0xFF9BFFB4),
        telemetryRedText = Color(0xFFFF7A7A),
        gridDot = Color(0x1C33FF66),
        cardCornerRadius = 4.dp,
        buttonCornerRadius = 3.dp,
        iconCornerRadius = 3.dp
    )

    LauncherThemeId.LUNAR_DARK -> LauncherPalette(
        id = id,
        isDark = true,
        isRetroSquare = true,
        isLunarFlight = true,
        background = Color(0xFF0A0D12),
        surface = Color(0xFF121821),
        surfaceElevated = Color(0xFF1A2331),
        border = Color(0xFF283548),
        borderStrong = Color(0xFF566E8C),
        ink = Color(0xFFF1F4F8),
        inkMuted = Color(0xFF94A7BD),
        accent = Color(0xFFC44D1B),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFFF08A5D),
        telemetryBlueText = Color(0xFF79B4F2),
        telemetryGoldText = Color(0xFFF0BC56),
        telemetryRedText = Color(0xFFFF6E6E),
        gridDot = Color(0x1AC8DCF5),
        cardCornerRadius = 4.dp,
        buttonCornerRadius = 3.dp,
        iconCornerRadius = 4.dp
    )

    LauncherThemeId.LUNAR_CHALK -> LauncherPalette(
        id = id,
        isDark = false,
        isRetroSquare = true,
        isLunarFlight = true,
        background = Color(0xFFECE9E1),
        surface = Color(0xFFF7F5F0),
        surfaceElevated = Color(0xFFE2DED4),
        border = Color(0xFFC2BDB0),
        borderStrong = Color(0xFF233245),
        ink = Color(0xFF151C26),
        inkMuted = Color(0xFF4F5D6F),
        accent = Color(0xFFB83E1B),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFFB33B19),
        telemetryBlueText = Color(0xFF1E4C7A),
        telemetryGoldText = Color(0xFF8A5A00),
        telemetryRedText = Color(0xFFA81D1D),
        gridDot = Color(0x16151C26),
        cardCornerRadius = 4.dp,
        buttonCornerRadius = 3.dp,
        iconCornerRadius = 4.dp
    )
}

@OptIn(ExperimentalTextApi::class)
private val CACHED_FONT_FAMILIES: Map<PixelFontChoice, FontFamily> by lazy {
    mapOf(
        PixelFontChoice.DOTO to FontFamily(
            Font(
                resId = R.font.doto_regular,
                weight = FontWeight.Normal,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(550),
                    FontVariation.Setting("ROND", 100f)
                )
            ),
            Font(
                resId = R.font.doto_regular,
                weight = FontWeight.Medium,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(650),
                    FontVariation.Setting("ROND", 100f)
                )
            ),
            Font(
                resId = R.font.doto_regular,
                weight = FontWeight.SemiBold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(750),
                    FontVariation.Setting("ROND", 100f)
                )
            ),
            Font(
                resId = R.font.doto_regular,
                weight = FontWeight.Bold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(850),
                    FontVariation.Setting("ROND", 100f)
                )
            )
        ),
        PixelFontChoice.DEPARTURE_MONO to FontFamily(
            Font(resId = R.font.departure_mono_regular, weight = FontWeight.Normal),
            Font(resId = R.font.departure_mono_regular, weight = FontWeight.Medium),
            Font(resId = R.font.departure_mono_regular, weight = FontWeight.SemiBold),
            Font(resId = R.font.departure_mono_regular, weight = FontWeight.Bold)
        ),
        PixelFontChoice.SILKSCREEN to FontFamily(
            Font(resId = R.font.silkscreen_regular, weight = FontWeight.Normal),
            Font(resId = R.font.silkscreen_regular, weight = FontWeight.Medium),
            Font(resId = R.font.silkscreen_bold, weight = FontWeight.SemiBold),
            Font(resId = R.font.silkscreen_bold, weight = FontWeight.Bold)
        ),
        PixelFontChoice.VT323 to FontFamily(
            Font(resId = R.font.vt323_regular, weight = FontWeight.Normal),
            Font(resId = R.font.vt323_regular, weight = FontWeight.Medium),
            Font(resId = R.font.vt323_regular, weight = FontWeight.SemiBold),
            Font(resId = R.font.vt323_regular, weight = FontWeight.Bold)
        )
    )
}

fun fontFamilyFor(choice: PixelFontChoice): FontFamily =
    CACHED_FONT_FAMILIES.getValue(choice)

fun buildLauncherTypography(
    displayChoice: PixelFontChoice,
    bodyChoice: PixelFontChoice,
    disableCursiveBreakingSpacing: Boolean = false
): Typography {
    val displayFamily = fontFamilyFor(displayChoice)
    val bodyFamily = fontFamilyFor(bodyChoice)
    val bodyScale = when (bodyChoice) {
        PixelFontChoice.VT323 -> 1.18f
        PixelFontChoice.SILKSCREEN -> 0.90f
        else -> 1.0f
    }
    val displayScale = when (displayChoice) {
        PixelFontChoice.VT323 -> 1.18f
        PixelFontChoice.SILKSCREEN -> 0.88f
        else -> 1.0f
    }
    fun spIfLatin(value: Float) = if (disableCursiveBreakingSpacing) 0.sp else value.sp

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (54f * displayScale).sp,
            lineHeight = (58f * displayScale).sp,
            letterSpacing = 2.sp
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (34f * displayScale).sp,
            lineHeight = (38f * displayScale).sp,
            letterSpacing = spIfLatin(1.5f)
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * displayScale).sp,
            lineHeight = (26f * displayScale).sp,
            letterSpacing = spIfLatin(1.0f)
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (15f * bodyScale).sp,
            lineHeight = (20f * bodyScale).sp,
            letterSpacing = spIfLatin(0.8f)
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * bodyScale).sp,
            lineHeight = (18f * bodyScale).sp,
            letterSpacing = spIfLatin(0.7f)
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * bodyScale).sp,
            lineHeight = (20f * bodyScale).sp,
            letterSpacing = spIfLatin(0.3f)
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12.5f * bodyScale).sp,
            lineHeight = (17.5f * bodyScale).sp,
            letterSpacing = spIfLatin(0.25f)
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (12f * bodyScale).sp,
            lineHeight = (16f * bodyScale).sp,
            letterSpacing = spIfLatin(1.1f)
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (10.5f * bodyScale).sp,
            lineHeight = (14f * bodyScale).sp,
            letterSpacing = spIfLatin(0.9f)
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (9.5f * bodyScale).sp,
            lineHeight = (12f * bodyScale).sp,
            letterSpacing = spIfLatin(0.8f)
        )
    )
}

val LocalLauncherPalette = staticCompositionLocalOf {
    paletteFor(LauncherThemeId.OBSIDIAN_DOT)
}

val LocalLauncherFonts = staticCompositionLocalOf {
    LauncherFonts(
        displayFamily = FontFamily.Monospace,
        bodyFamily = FontFamily.Monospace,
        displayChoice = PixelFontChoice.DOTO,
        bodyChoice = PixelFontChoice.DEPARTURE_MONO
    )
}

@Composable
fun MoonmarkTheme(
    themeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    displayFont: PixelFontChoice = PixelFontChoice.DOTO,
    bodyFont: PixelFontChoice = PixelFontChoice.DEPARTURE_MONO,
    contrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD,
    languageMode: AppLanguageMode = AppLanguageMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val palette = remember(themeId, contrast) { paletteFor(themeId, contrast) }
    val fonts = remember(displayFont, bodyFont) {
        LauncherFonts(
            displayFamily = fontFamilyFor(displayFont),
            bodyFamily = fontFamilyFor(bodyFont),
            displayChoice = displayFont,
            bodyChoice = bodyFont
        )
    }
    val localeLang = LocalConfiguration.current.locales.let {
        if (!it.isEmpty) it[0].language.lowercase() else "en"
    }
    val isPersian = remember(languageMode, localeLang) {
        resolveIsPersian(languageMode, localeLang)
    }
    val appStrings = remember(isPersian) { stringsFor(isPersian) }
    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
    val disableCursiveBreakingSpacing = isPersian || localeLang == "fa" || localeLang == "ar"
    val typography = remember(displayFont, bodyFont, disableCursiveBreakingSpacing) {
        buildLauncherTypography(displayFont, bodyFont, disableCursiveBreakingSpacing)
    }
    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                background = palette.background,
                onBackground = palette.ink,
                surface = palette.surface,
                onSurface = palette.ink,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.inkMuted,
                outline = palette.border
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                background = palette.background,
                onBackground = palette.ink,
                surface = palette.surface,
                onSurface = palette.ink,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.inkMuted,
                outline = palette.border
            )
        }
    }

    CompositionLocalProvider(
        LocalLauncherPalette provides palette,
        LocalLauncherFonts provides fonts,
        LocalAppStrings provides appStrings,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
