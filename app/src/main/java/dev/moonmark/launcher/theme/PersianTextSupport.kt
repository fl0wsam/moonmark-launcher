package dev.moonmark.launcher.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/**
 * Helpers that preserve Persian/Arabic cursive ligature joining on Android.
 * Positive letterSpacing in Skia/HarfBuzz disables cursive shaping for Arabic-script letters;
 * collapsing letterSpacing to 0.sp whenever Persian/Arabic codepoints are present restores
 * native cursive rendering while keeping Latin pixel telemetry crisp.
 */
object PersianTextSupport {

    fun containsPersianOrArabic(text: String): Boolean {
        for (i in text.indices) {
            val code = text[i].code
            if (
                code in 0x0600..0x06FF ||
                code in 0x0750..0x077F ||
                code in 0x08A0..0x08FF ||
                code in 0xFB50..0xFDFF ||
                code in 0xFE70..0xFEFF
            ) {
                return true
            }
        }
        return false
    }
}

fun TextStyle.forBilingualText(text: String): TextStyle =
    if (PersianTextSupport.containsPersianOrArabic(text)) copy(letterSpacing = 0.sp) else this
