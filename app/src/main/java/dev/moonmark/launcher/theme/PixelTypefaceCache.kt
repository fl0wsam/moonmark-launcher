package dev.moonmark.launcher.theme

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import dev.moonmark.launcher.R
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared Android Typeface cache for non-Compose surfaces (WallpaperService & InputMethodService)
 * so both Live Wallpaper and MOONMARK Keyboard render with the exact bundled SIL OFL pixel fonts.
 */
object PixelTypefaceCache {

    private val cache = ConcurrentHashMap<String, Typeface>()

    fun get(context: Context, choice: PixelFontChoice, bold: Boolean = false): Typeface {
        val key = "${choice.name}_$bold"
        cache[key]?.let { return it }

        val resId = when (choice) {
            PixelFontChoice.DOTO -> R.font.doto_regular
            PixelFontChoice.DEPARTURE_MONO -> R.font.departure_mono_regular
            PixelFontChoice.SILKSCREEN -> if (bold) R.font.silkscreen_bold else R.font.silkscreen_regular
            PixelFontChoice.VT323 -> R.font.vt323_regular
        }

        val loaded = runCatching {
            val base = ResourcesCompat.getFont(context.applicationContext, resId)
            if (base != null) {
                if (bold && choice != PixelFontChoice.SILKSCREEN) {
                    Typeface.create(base, Typeface.BOLD)
                } else {
                    base
                }
            } else {
                null
            }
        }.getOrNull() ?: if (bold) {
            Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        } else {
            Typeface.MONOSPACE
        }

        cache[key] = loaded
        return loaded
    }

    fun persianFallback(bold: Boolean = true): Typeface {
        return cache.getOrPut("PERSIAN_FALLBACK_$bold") {
            Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    }
}
