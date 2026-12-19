package dev.moonmark.launcher.model

enum class WallpaperStyle(
    val displayName: String,
    val shortCode: String,
    val subtitle: String
) {
    DOT_MATRIX("DOT MATRIX", "DOT", "Precision dot-matrix grid with breathing pulse"),
    GLYPH_RINGS("GLYPH RINGS", "GLY", "Concentric dot-matrix rings & telemetry arcs"),
    PIXEL_HORIZON("PIXEL HORIZON", "HRZ", "1-bit Bayer dither sky & retro pixel horizon"),
    MATRIX_RAIN("MATRIX RAIN", "MTX", "Monospace falling glyph stream & faint grid"),
    TERMINAL_GRID("TERMINAL GRID", "TRM", "Drafting grid, subtle scanlines & oscilloscope"),
    LUNAR_ORBIT("LUNAR ORBIT", "ORB", "Deep-space orbital chart & parallax stars"),
    LUNAR_PHASE("LUNAR PHASE", "MOON", "Live astronomical dot-matrix moon phase & telemetry")
}

enum class HomeBackdropMode(
    val displayName: String,
    val shortCode: String,
    val subtitle: String
) {
    CLASSIC_DOTS("CLASSIC DOTS", "DOTS", "Standard MOONMARK solid backdrop & dot grid"),
    MOONMARK_WALLPAPER("WALLPAPER STYLE", "ART", "Render selected MOONMARK wallpaper behind Home"),
    SYSTEM_LIVE("LIVE WALLPAPER", "LIVE", "Transparent Home revealing Android Live Wallpaper")
}

enum class WallpaperTarget(val displayName: String) {
    LOCK("LOCK"),
    HOME("HOME"),
    BOTH("BOTH")
}

enum class KeyboardLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String
) {
    EN("EN", "ENGLISH", "EN"),
    FA("FA", "PERSIAN", "فا")
}

enum class KeyboardHeightPreset(
    val displayName: String,
    val keyHeightDp: Float
) {
    COMPACT("COMPACT", 40f),
    STANDARD("STD", 45f),
    TALL("TALL", 51f)
}

enum class KeyboardHapticStrength(
    val displayName: String,
    val shortCode: String,
    val amplitude: Int,
    val durationMs: Long
) {
    OFF("OFF", "OFF", 0, 0L),
    TICK("LIGHT TICK", "TICK", 45, 7L),
    CLICK("CRISP CLICK", "CLK", 95, 12L),
    STRONG("STRONG", "MAX", 180, 18L)
}
