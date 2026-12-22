package dev.moonmark.launcher.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeProviderCompat
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.LauncherPalette
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.theme.PixelTypefaceCache
import dev.moonmark.launcher.theme.paletteFor
import kotlin.math.abs
import kotlin.math.roundToInt

data class KeyboardVisualConfig(
    val themeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    val contrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD,
    val bodyFont: PixelFontChoice = PixelFontChoice.DEPARTURE_MONO,
    val dotDensity: DotGridDensity = DotGridDensity.NORMAL,
    val heightPreset: KeyboardHeightPreset = KeyboardHeightPreset.STANDARD,
    val showDotBackdrop: Boolean = true,
    val liteMode: Boolean = false,
    val longPressDelayMs: Int = 360
)

interface KeyboardViewListener {
    fun onKeyFeedback(isAction: Boolean)
    fun onCharacterCommitted(text: String)
    fun onActionTriggered(action: KeyAction)
    fun onBackspaceTap()
    fun onBackspaceDeleteWord()
    fun onCursorMove(delta: Int)
    fun onCursorSelectMove(delta: Int) {}
    fun onSelectPixelCategory(category: PixelSymbolCategory)
    fun onSuggestionSelected(word: String) {}
    fun onDismissSuggestions() {}
    fun onSwitchToNextIme() {}
}

/**
 * Ultra-lightweight, zero-latency hardware-accelerated Canvas keyboard view rendered in MOONMARK's
 * exact Dot-Matrix / Retro Pixel aesthetic (all 8 themes, 4 SIL OFL pixel fonts, dot-matrix shader).
 * Supports two-thumb rapid typing, long-press alternate popups, spacebar cursor trackpad,
 * backspace hold-repeat + swipe-left word delete, and 8-inch tablet centered ergonomics.
 */
class MoonmarkKeyboardView(
    context: Context,
    private val listener: KeyboardViewListener
) : View(context) {

    private data class LaidOutKey(
        val spec: KeySpec,
        val rect: RectF,
        val usePersianPaint: Boolean = false,
        val hintPersian: Boolean = false,
        val fittedTextSize: Float = 0f,
        val baselineOffset: Float = 0f
    )

    private data class TopBarItem(
        val label: String,
        val rect: RectF,
        val action: KeyAction? = null,
        val pixelCategory: PixelSymbolCategory? = null,
        val suggestionWord: String? = null,
        val dismissSuggestions: Boolean = false,
        val isAccent: Boolean = false,
        val isActive: Boolean = false,
        val isEnabled: Boolean = true,
        val isPersian: Boolean = false,
        val isEmoji: Boolean = false,
        val showThemeDot: Boolean = false,
        val showPixelGridIcon: Boolean = false,
        val fittedTextSize: Float = 0f,
        val textWidth: Float = 0f,
        val baselineOffset: Float = 0f
    )

    private var visualConfig: KeyboardVisualConfig = KeyboardVisualConfig()
    private var palette: LauncherPalette = paletteFor(visualConfig.themeId, visualConfig.contrast)
    private var runtimeState: KeyboardRuntimeState = KeyboardRuntimeState()
    private var cachedRowsState: KeyboardRuntimeState? = null
    private var cachedBuiltRows: List<List<KeySpec>> = emptyList()
    private var hasClipboardText: Boolean = false
    private var bottomInsetPx: Int = 0
    private var hoveredVirtualId: Int = View.NO_ID
    private val tempBoundsRect = Rect()
    private val tempScreenLoc = IntArray(2)
    private val accessibilityManager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

    private val dp: Float = resources.displayMetrics.density.coerceAtLeast(1f)
    private val handler = Handler(Looper.getMainLooper())

    private var laidOutKeys: List<LaidOutKey> = emptyList()
    private var topBarItems: List<TopBarItem> = emptyList()
    private var activeKey: LaidOutKey? = null
    private var activeTopItem: TopBarItem? = null
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID

    // Gesture & popup state
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var isSpaceTrackpad: Boolean = false
    private var pixelSwipeConsumed: Boolean = false
    private var trackpadLastX: Float = 0f
    private var backspaceWordDeleted: Boolean = false
    private var backspaceRepeatFired: Boolean = false
    private val glyphSupportCache = HashMap<String, Boolean>(256)
    private val emojiCheckPaint = Paint().apply { typeface = Typeface.DEFAULT }
    private var popupKey: LaidOutKey? = null
    private var popupOptions: List<String> = emptyList()
    private var popupRects: List<RectF> = emptyList()
    private var popupContainerRect: RectF = RectF()
    private var popupSelectedIndex: Int = 0

    // Cached paints & shader (zero allocations during onDraw)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotShaderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedDotShaderKey: String = ""
    private var cachedDotShaderBitmap: Bitmap? = null
    private val keyFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val keyStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
    private val badgeDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
        strokeJoin = Paint.Join.MITER
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconPath = Path()
    private val previewRect = RectF()
    private val reusableFm = Paint.FontMetrics()

    private var pixelTypeface: Typeface = PixelTypefaceCache.get(context, visualConfig.bodyFont)
    private val persianTypeface: Typeface = PixelTypefaceCache.persianFallback(bold = true)

    private val longPressRunnable = Runnable {
        val target = activeKey ?: return@Runnable
        if (target.spec.action == KeyAction.SWITCH_LANGUAGE) {
            activeKey = null
            listener.onKeyFeedback(isAction = true)
            listener.onSwitchToNextIme()
            invalidate()
        } else if (target.spec.alternates.isNotEmpty() && !isSpaceTrackpad) {
            openAlternatePopup(target)
            listener.onKeyFeedback(isAction = false)
            invalidate()
        }
    }

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            val target = activeKey
            if (target != null && target.spec.action == KeyAction.BACKSPACE && !backspaceWordDeleted) {
                backspaceRepeatFired = true
                listener.onBackspaceTap()
                handler.postDelayed(this, 55L)
            }
        }
    }

    init {
        isClickable = true
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setAccessibilityDelegate(this, KeyboardAccessibilityDelegate())
    }

    private fun isGlyphSupported(token: String): Boolean {
        return glyphSupportCache.getOrPut(token) {
            runCatching { emojiCheckPaint.hasGlyph(token) }.getOrDefault(true)
        }
    }

    private fun getBuiltRows(): List<List<KeySpec>> {
        if (cachedRowsState != runtimeState || cachedBuiltRows.isEmpty()) {
            cachedRowsState = runtimeState
            cachedBuiltRows = KeyboardLayoutEngine.buildRows(runtimeState, ::isGlyphSupported)
        }
        return cachedBuiltRows
    }

    fun applyRuntimeState(
        state: KeyboardRuntimeState,
        clipboardAvailable: Boolean
    ) {
        val sizeChanged = state.showNumberRow != runtimeState.showNumberRow ||
            state.page != runtimeState.page
        runtimeState = state
        hasClipboardText = clipboardAvailable
        if (sizeChanged) {
            requestLayout()
        }
        if (width > 0 && height > 0) {
            computeGeometry(width, height)
        }
        invalidate()
    }

    fun applyConfig(
        visual: KeyboardVisualConfig,
        state: KeyboardRuntimeState,
        clipboardAvailable: Boolean
    ) {
        val sizeChanged = visual.heightPreset != visualConfig.heightPreset ||
            state.showNumberRow != runtimeState.showNumberRow ||
            state.page != runtimeState.page
        visualConfig = visual
        palette = paletteFor(visual.themeId, visual.contrast)
        pixelTypeface = PixelTypefaceCache.get(context, visual.bodyFont)
        runtimeState = state
        hasClipboardText = clipboardAvailable
        rebuildDotShaderIfNeeded()
        if (sizeChanged) {
            requestLayout()
        }
        if (width > 0 && height > 0) {
            computeGeometry(width, height)
        }
        invalidate()
    }

    fun setBottomSystemInset(insetPx: Int) {
        val safe = insetPx.coerceAtLeast(0)
        if (safe != bottomInsetPx) {
            bottomInsetPx = safe
            requestLayout()
        }
    }

    fun clearActiveGestures() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(backspaceRepeatRunnable)
        activeKey = null
        activeTopItem = null
        activePointerId = MotionEvent.INVALID_POINTER_ID
        isSpaceTrackpad = false
        backspaceWordDeleted = false
        backspaceRepeatFired = false
        dismissPopup()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(1)
        val rows = getBuiltRows()
        val rowCount = rows.size.coerceAtLeast(4)
        val hasSlimNumberRow = runtimeState.page == KeyboardPage.ALPHA && runtimeState.showNumberRow && rowCount >= 5

        val topBarH = (34f * dp)
        val baseKeyH = visualConfig.heightPreset.keyHeightDp * dp
        val mainKeyH = if (hasSlimNumberRow) baseKeyH * 0.96f else baseKeyH
        val numRowH = mainKeyH * 0.78f
        val keysTotalH = if (hasSlimNumberRow) {
            numRowH + (rowCount - 1) * mainKeyH
        } else {
            rowCount * mainKeyH
        }
        val rowGap = (5f * dp)
        val verticalPad = (12f * dp)

        val totalH = (topBarH + keysTotalH + (rowCount - 1) * rowGap + verticalPad + bottomInsetPx)
            .roundToInt()
        setMeasuredDimension(w, totalH)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildDotShaderIfNeeded()
        computeGeometry(w, h)
    }

    private fun rebuildDotShaderIfNeeded() {
        if (!visualConfig.showDotBackdrop) {
            dotShaderPaint.shader = null
            cachedDotShaderBitmap = null
            cachedDotShaderKey = ""
            return
        }
        val key = "${palette.id}_${palette.gridDot.toArgb()}_${palette.isRetroSquare}_${visualConfig.dotDensity}"
        if (key == cachedDotShaderKey && dotShaderPaint.shader != null) return
        cachedDotShaderKey = key

        val baseDp = if (palette.isRetroSquare) {
            visualConfig.dotDensity.spacingDp * 0.72f
        } else {
            visualConfig.dotDensity.spacingDp
        }
        val tilePx = (baseDp * dp).roundToInt().coerceAtLeast(8)
        val dotR = (if (palette.isRetroSquare) 0.9f else 1.1f) * dp
        val tileBitmap = Bitmap.createBitmap(tilePx, tilePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(tileBitmap)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.gridDot.toArgb()
            style = Paint.Style.FILL
        }
        val center = tilePx / 2f
        if (palette.isRetroSquare) {
            c.drawRect(center - dotR, center - dotR, center + dotR, center + dotR, p)
        } else {
            c.drawCircle(center, center, dotR, p)
        }
        dotShaderPaint.shader = BitmapShader(tileBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        // Avoid calling recycle() while HWUI RenderThread may still draw the previous DisplayList
        cachedDotShaderBitmap = tileBitmap
    }

    override fun onDetachedFromWindow() {
        clearActiveGestures()
        dotShaderPaint.shader = null
        cachedDotShaderBitmap = null
        cachedDotShaderKey = ""
        super.onDetachedFromWindow()
    }

    private fun computeGeometry(viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0) return

        val screenWidthDp = viewW / dp
        val contentWidthDp = KeyboardTextLogic.computeKeyboardContentWidthDp(screenWidthDp)
        val contentW = (contentWidthDp * dp).coerceAtMost(viewW.toFloat())
        val sideMargin = ((viewW - contentW) * 0.5f).coerceAtLeast(4f * dp)
        val usableW = (viewW - sideMargin * 2f).coerceAtLeast(100f)

        // 1. Top utility strip (34dp)
        val topBarTop = 5f * dp
        val topBarH = 26f * dp
        val topGap = 5f * dp
        val topItems = mutableListOf<TopBarItem>()

        if (runtimeState.page == KeyboardPage.PIXEL_SYMBOLS) {
            val cats = PixelSymbolCategory.entries
            val totalWeight = cats.size.toFloat() + 0.9f
            var curX = sideMargin
            val catGap = 3f * dp
            val availW = usableW - catGap * cats.size
            cats.forEach { cat ->
                val itemW = availW * (1f / totalWeight)
                topItems += TopBarItem(
                    label = cat.label,
                    rect = RectF(curX, topBarTop, curX + itemW, topBarTop + topBarH),
                    pixelCategory = cat,
                    isActive = runtimeState.pixelCategory == cat,
                    isEmoji = cat.isEmojiTab
                )
                curX += itemW + catGap
            }
            val closeW = availW * (0.9f / totalWeight)
            topItems += TopBarItem(
                label = "✕",
                rect = RectF(curX, topBarTop, curX + closeW, topBarTop + topBarH),
                action = KeyAction.SWITCH_PAGE_ALPHA,
                isAccent = true
            )
        } else if (runtimeState.page == KeyboardPage.CLIPBOARD) {
            val count = runtimeState.clipboardHistory.size
            val headerW = (usableW - topGap * 2f) * 0.62f
            val clearW = (usableW - topGap * 2f) * 0.24f
            val closeW = (usableW - topGap * 2f) * 0.14f
            var curX = sideMargin
            topItems += TopBarItem(
                label = "CLIPBOARD [$count/${ClipboardHistoryLogic.MAX_ITEMS}]",
                rect = RectF(curX, topBarTop, curX + headerW, topBarTop + topBarH),
                isActive = true,
                isEnabled = false
            )
            curX += headerW + topGap
            topItems += TopBarItem(
                label = "CLEAR",
                rect = RectF(curX, topBarTop, curX + clearW, topBarTop + topBarH),
                action = KeyAction.CLEAR_CLIPBOARD_HISTORY,
                isEnabled = count > 0
            )
            curX += clearW + topGap
            topItems += TopBarItem(
                label = "✕",
                rect = RectF(curX, topBarTop, curX + closeW, topBarTop + topBarH),
                action = KeyAction.SWITCH_PAGE_ALPHA,
                isAccent = true
            )
        } else if (runtimeState.page == KeyboardPage.ALPHA && runtimeState.suggestions.isNotEmpty()) {
            val words = runtimeState.suggestions.take(3)
            val backW = 30f * dp
            val totalGap = topGap * words.size
            val wordW = ((usableW - backW - totalGap) / words.size.toFloat()).coerceAtLeast(48f * dp)
            var curX = sideMargin
            topItems += TopBarItem(
                label = "‹",
                rect = RectF(curX, topBarTop, curX + backW, topBarTop + topBarH),
                dismissSuggestions = true
            )
            curX += backW + topGap
            words.forEachIndexed { idx, word ->
                topItems += TopBarItem(
                    label = word,
                    rect = RectF(curX, topBarTop, curX + wordW, topBarTop + topBarH),
                    suggestionWord = word,
                    isActive = idx == 0,
                    isPersian = KeyboardTextLogic.isPersianOrArabic(word)
                )
                curX += wordW + topGap
            }
        } else {
            data class StripDef(
                val label: String,
                val weight: Float,
                val action: KeyAction,
                val isActive: Boolean = false,
                val isEnabled: Boolean = true,
                val isPersian: Boolean = false,
                val showDot: Boolean = false,
                val showGridIcon: Boolean = false
            )

            val clipCount = runtimeState.clipboardHistory.size
            val clipLabel = when {
                clipCount > 0 -> "CLIP $clipCount"
                hasClipboardText -> "PASTE"
                else -> "CLIP"
            }

            val defs = listOf(
                StripDef(
                    label = palette.id.shortCode,
                    weight = 1.25f,
                    action = KeyAction.OPEN_SETTINGS,
                    showDot = true
                ),
                StripDef(
                    label = if (runtimeState.language == KeyboardLanguage.FA) "FA" else "EN",
                    weight = 1.05f,
                    action = KeyAction.SWITCH_LANGUAGE,
                    isActive = runtimeState.language == KeyboardLanguage.FA
                ),
                StripDef(
                    label = "PX",
                    weight = 1.2f,
                    action = KeyAction.TOGGLE_PIXEL_PANEL,
                    showGridIcon = true
                ),
                StripDef(
                    label = clipLabel,
                    weight = 1.3f,
                    action = KeyAction.TOGGLE_CLIPBOARD_PANEL,
                    isActive = clipCount > 0 || hasClipboardText,
                    isEnabled = true
                ),
                StripDef(
                    label = "◄",
                    weight = 0.85f,
                    action = KeyAction.CURSOR_LEFT
                ),
                StripDef(
                    label = "►",
                    weight = 0.85f,
                    action = KeyAction.CURSOR_RIGHT
                ),
                StripDef(
                    label = "CFG",
                    weight = 1.05f,
                    action = KeyAction.OPEN_SETTINGS
                )
            )
            val totalWeight = defs.sumOf { it.weight.toDouble() }.toFloat()
            val availW = usableW - topGap * (defs.size - 1)
            var curX = sideMargin
            defs.forEach { d ->
                val itemW = availW * (d.weight / totalWeight)
                topItems += TopBarItem(
                    label = d.label,
                    rect = RectF(curX, topBarTop, curX + itemW, topBarTop + topBarH),
                    action = d.action,
                    isActive = d.isActive,
                    isEnabled = d.isEnabled,
                    isPersian = d.isPersian,
                    showThemeDot = d.showDot,
                    showPixelGridIcon = d.showGridIcon
                )
                curX += itemW + topGap
            }
        }
        topBarItems = topItems.map { item ->
            labelPaint.typeface = when {
                item.isEmoji -> Typeface.DEFAULT
                item.isPersian -> persianTypeface
                else -> pixelTypeface
            }
            val iconExtraW = when {
                item.showThemeDot -> 11f * dp
                item.showPixelGridIcon -> 14f * dp
                else -> 0f
            }
            val textSize = fitTextSize(
                text = item.label,
                maxWidth = item.rect.width() - iconExtraW - if (item.isEmoji) 4f * dp else 10f * dp,
                preferredSp = when {
                    item.isEmoji -> 13.5f
                    item.isPersian -> 11.5f
                    else -> 10.5f * fontScaleFactor()
                }
            )
            labelPaint.textSize = textSize
            val textW = labelPaint.measureText(item.label)
            labelPaint.getFontMetrics(reusableFm)
            val baselineOffset = -(reusableFm.ascent + reusableFm.descent) * 0.5f
            item.copy(
                fittedTextSize = textSize,
                textWidth = textW,
                baselineOffset = baselineOffset
            )
        }

        // 2. Main key rows (slim 0.78x number row + full-proportion letter/action rows)
        val rows = getBuiltRows()
        val gridTop = topBarTop + topBarH + 6f * dp
        val gridBottom = (viewH - bottomInsetPx - 6f * dp).coerceAtLeast(gridTop + 40f)
        val rowGap = 5f * dp
        val keyGap = if (rows.any { it.size >= 11 }) 3.5f * dp else 4.5f * dp
        val hasSlimNumberRow = runtimeState.page == KeyboardPage.ALPHA && runtimeState.showNumberRow && rows.size >= 5
        val rowWeights = rows.indices.map { idx -> if (hasSlimNumberRow && idx == 0) 0.78f else 1f }
        val totalRowWeight = rowWeights.sum().coerceAtLeast(1f)
        val availGridH = (gridBottom - gridTop - rowGap * (rows.size - 1)).coerceAtLeast(40f)

        val keys = ArrayList<LaidOutKey>(48)
        var curY = gridTop
        rows.forEachIndexed { rowIdx, row ->
            val rowH = availGridH * (rowWeights[rowIdx] / totalRowWeight)
            val top = curY
            val bottom = top + rowH
            curY = bottom + rowGap

            // Center shorter alpha rows (e.g., ASDFGHJKL 9-key row) slightly inward like a real keyboard
            val rowWeightSum = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val isIndentedAlphaRow = runtimeState.page == KeyboardPage.ALPHA &&
                runtimeState.language == KeyboardLanguage.EN &&
                row.size == 9
            val rowInset = if (isIndentedAlphaRow) usableW * 0.045f else 0f
            val rowUsableW = (usableW - rowInset * 2f).coerceAtLeast(80f)
            val totalKeyW = rowUsableW - keyGap * (row.size - 1)

            var curX = sideMargin + rowInset
            row.forEach { spec ->
                val kw = totalKeyW * (spec.weight / rowWeightSum)
                val rect = RectF(curX, top, curX + kw, bottom)
                val usePersian = spec.isPersianScript ||
                    (KeyboardTextLogic.isPersianOrArabic(spec.label) && spec.action != KeyAction.SPACE)
                val hintPersian = spec.hint.isNotEmpty() && KeyboardTextLogic.isPersianOrArabic(spec.hint)
                labelPaint.typeface = when {
                    spec.isEmoji -> Typeface.DEFAULT
                    usePersian -> persianTypeface
                    else -> pixelTypeface
                }
                val baseSp = when {
                    spec.action == KeyAction.SPACE -> if (usePersian) 12.5f else 10.5f * fontScaleFactor()
                    spec.isEmoji -> 19f
                    usePersian && (spec.isModifier || spec.isAccent) -> 13f
                    spec.isModifier || spec.isAccent -> 12.5f * fontScaleFactor()
                    usePersian -> 18f
                    spec.label.length > 2 -> 12f * fontScaleFactor()
                    else -> 17f * fontScaleFactor()
                }
                val fitted = fitTextSize(
                    text = spec.label,
                    maxWidth = rect.width() - 6f * dp,
                    preferredSp = baseSp
                )
                labelPaint.textSize = fitted
                labelPaint.getFontMetrics(reusableFm)
                val baselineOffset = -(reusableFm.ascent + reusableFm.descent) * 0.5f
                keys += LaidOutKey(
                    spec = spec,
                    rect = rect,
                    usePersianPaint = usePersian,
                    hintPersian = hintPersian,
                    fittedTextSize = fitted,
                    baselineOffset = baselineOffset
                )
                curX += kw + keyGap
            }
        }
        laidOutKeys = keys
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // 1. Background & Dot-Matrix Shader
        bgPaint.color = palette.background.toArgb()
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        if (visualConfig.showDotBackdrop && dotShaderPaint.shader != null) {
            canvas.drawRect(0f, 0f, w, h, dotShaderPaint)
        }

        // Top hardware border rule (4-color orbital stripe on Lunar Flight themes!)
        if (palette.isLunarFlight) {
            val bandW = w / 4f
            val stripeH = 2.5f * dp
            OrbitalStripeColors.Stripe.forEachIndexed { idx, color ->
                keyFillPaint.color = color.toArgb()
                canvas.drawRect(idx * bandW, 0f, (idx + 1) * bandW, stripeH, keyFillPaint)
            }
        } else {
            keyStrokePaint.strokeWidth = 1.5f * dp
            keyStrokePaint.color = palette.borderStrong.toArgb()
            canvas.drawLine(0f, 0.75f * dp, w, 0.75f * dp, keyStrokePaint)
        }

        val cornerR = if (palette.isRetroSquare) 3f * dp else 8f * dp
        val chipCornerR = if (palette.isRetroSquare) 2.5f * dp else 999f * dp
        val strokeW = (if (palette.isRetroSquare) 1.5f else 1.0f) * dp

        // 2. Top Utility Strip
        topBarItems.forEach { item ->
            val pressed = activeTopItem === item
            val fillColor = when {
                pressed -> palette.ink.toArgb()
                item.isAccent -> palette.accent.toArgb()
                item.isActive -> palette.surfaceElevated.toArgb()
                else -> palette.surface.toArgb()
            }
            val borderColor = when {
                pressed -> palette.accent.toArgb()
                item.isAccent -> palette.accent.toArgb()
                item.isActive -> palette.borderStrong.toArgb()
                else -> palette.border.toArgb()
            }
            val textColor = when {
                !item.isEnabled -> palette.inkMuted.copy(alpha = 0.45f).toArgb()
                pressed -> palette.background.toArgb()
                item.isAccent -> palette.onAccent.toArgb()
                item.isActive -> palette.ink.toArgb()
                else -> palette.inkMuted.toArgb()
            }

            keyFillPaint.color = fillColor
            canvas.drawRoundRect(item.rect, chipCornerR, chipCornerR, keyFillPaint)
            keyStrokePaint.strokeWidth = strokeW
            keyStrokePaint.color = borderColor
            canvas.drawRoundRect(item.rect, chipCornerR, chipCornerR, keyStrokePaint)

            labelPaint.typeface = when {
                item.isEmoji -> Typeface.DEFAULT
                item.isPersian -> persianTypeface
                else -> pixelTypeface
            }
            labelPaint.color = textColor
            labelPaint.textSize = item.fittedTextSize
            val textW = item.textWidth
            val baseline = item.rect.centerY() + item.baselineOffset

            if (item.showThemeDot) {
                val dotSize = 5.5f * dp
                val gap = 5f * dp
                val groupW = dotSize + gap + textW
                val startX = item.rect.centerX() - groupW * 0.5f
                val dotCx = startX + dotSize * 0.5f
                val dotCy = item.rect.centerY()
                val dotR = dotSize * 0.5f
                badgeDotPaint.color = palette.accent.toArgb()
                if (palette.isRetroSquare) {
                    canvas.drawRect(dotCx - dotR, dotCy - dotR, dotCx + dotR, dotCy + dotR, badgeDotPaint)
                } else {
                    canvas.drawCircle(dotCx, dotCy, dotR, badgeDotPaint)
                }
                canvas.drawText(item.label, startX + dotSize + gap + textW * 0.5f, baseline, labelPaint)
            } else if (item.showPixelGridIcon) {
                val gridSize = 9f * dp
                val gap = 4.5f * dp
                val groupW = gridSize + gap + textW
                val startX = item.rect.centerX() - groupW * 0.5f
                drawMiniPixelGridIcon(
                    canvas = canvas,
                    left = startX,
                    centerY = item.rect.centerY(),
                    size = gridSize,
                    color = textColor
                )
                canvas.drawText(item.label, startX + gridSize + gap + textW * 0.5f, baseline, labelPaint)
            } else {
                canvas.drawText(item.label, item.rect.centerX(), baseline, labelPaint)
            }
        }

        // 3. Key Grid
        laidOutKeys.forEach { item ->
            val spec = item.spec
            val pressed = activeKey === item && popupKey == null
            val keyCorner = if (spec.isAccent && !palette.isRetroSquare) 12f * dp else cornerR

            val fillColor = when {
                pressed -> palette.ink.toArgb()
                spec.isAccent -> palette.accent.toArgb()
                spec.isActive -> palette.ink.toArgb()
                spec.isModifier -> palette.surface.toArgb()
                else -> palette.surfaceElevated.toArgb()
            }
            val borderColor = when {
                pressed -> palette.accent.toArgb()
                spec.isAccent -> palette.accent.toArgb()
                spec.isActive -> palette.ink.toArgb()
                spec.isModifier -> palette.borderStrong.toArgb()
                else -> palette.border.toArgb()
            }
            val fgColor = when {
                pressed -> palette.background.toArgb()
                spec.isAccent -> palette.onAccent.toArgb()
                spec.isActive -> palette.background.toArgb()
                else -> palette.ink.toArgb()
            }

            keyFillPaint.color = fillColor
            canvas.drawRoundRect(item.rect, keyCorner, keyCorner, keyFillPaint)
            keyStrokePaint.strokeWidth = strokeW
            keyStrokePaint.color = borderColor
            canvas.drawRoundRect(item.rect, keyCorner, keyCorner, keyStrokePaint)

            // Caps-lock accent dot indicator on Shift key
            if (spec.action == KeyAction.SHIFT && runtimeState.shiftState == ShiftState.CAPS_LOCK) {
                val dotR = 2.6f * dp
                val dx = item.rect.right - 7f * dp
                val dy = item.rect.top + 7f * dp
                badgeDotPaint.color = palette.accent.toArgb()
                if (palette.isRetroSquare) {
                    canvas.drawRect(dx - dotR, dy - dotR, dx + dotR, dy + dotR, badgeDotPaint)
                } else {
                    canvas.drawCircle(dx, dy, dotR, badgeDotPaint)
                }
            }

            // Secondary long-press corner hint (e.g., ژ on ز, آ on ا, 1 on q)
            if (spec.hint.isNotEmpty() && !pressed) {
                hintPaint.typeface = if (item.hintPersian) persianTypeface else pixelTypeface
                hintPaint.color = palette.inkMuted.toArgb()
                hintPaint.textSize = (8.5f * dp).coerceAtLeast(8f)
                canvas.drawText(
                    spec.hint,
                    item.rect.right - 3.5f * dp,
                    item.rect.top + 10.5f * dp,
                    hintPaint
                )
            }

            // Primary label or crisp custom hardware vector icon (Shift, Backspace, Return)
            when {
                spec.action == KeyAction.SHIFT -> {
                    drawShiftKeyIcon(
                        canvas = canvas,
                        rect = item.rect,
                        shiftState = runtimeState.shiftState,
                        fgColor = fgColor
                    )
                }
                spec.action == KeyAction.BACKSPACE -> {
                    drawBackspaceKeyIcon(
                        canvas = canvas,
                        rect = item.rect,
                        fgColor = fgColor
                    )
                }
                spec.action == KeyAction.ENTER && spec.label == "↵" -> {
                    drawReturnKeyIcon(
                        canvas = canvas,
                        rect = item.rect,
                        fgColor = fgColor
                    )
                }
                else -> {
                    val trackpadOverride = spec.action == KeyAction.SPACE && isSpaceTrackpad
                    val displayLabel = if (trackpadOverride) {
                        if (runtimeState.shiftState != ShiftState.OFF) "◄  SELECT  ►" else "◄  CURSOR  ►"
                    } else {
                        spec.label
                    }
                    labelPaint.typeface = when {
                        trackpadOverride -> pixelTypeface
                        spec.isEmoji -> Typeface.DEFAULT
                        item.usePersianPaint -> persianTypeface
                        else -> pixelTypeface
                    }
                    labelPaint.color = fgColor
                    labelPaint.textSize = if (trackpadOverride) {
                        fitTextSize(displayLabel, item.rect.width() - 6f * dp, 10.5f * fontScaleFactor())
                    } else {
                        item.fittedTextSize
                    }
                    val baseline = if (trackpadOverride) {
                        labelPaint.getFontMetrics(reusableFm)
                        item.rect.centerY() - (reusableFm.ascent + reusableFm.descent) * 0.5f
                    } else {
                        item.rect.centerY() + item.baselineOffset
                    }
                    canvas.drawText(displayLabel, item.rect.centerX(), baseline, labelPaint)
                }
            }
        }

        // 4. Floating Key Preview Bubble (on single character press when popup isn't open)
        val pressedKey = activeKey
        if (pressedKey != null &&
            popupKey == null &&
            !visualConfig.liteMode &&
            runtimeState.page != KeyboardPage.CLIPBOARD &&
            pressedKey.spec.action == KeyAction.CHAR &&
            pressedKey.spec.output.isNotEmpty()
        ) {
            drawKeyPreviewOverlay(canvas, pressedKey, cornerR)
        }

        // 5. Long-Press Alternates Hardware Popup
        if (popupKey != null && popupOptions.isNotEmpty()) {
            drawAlternatePopup(canvas, cornerR)
        }
    }

    private fun drawKeyPreviewOverlay(canvas: Canvas, item: LaidOutKey, cornerR: Float) {
        val bubbleW = (item.rect.width() * 1.28f).coerceAtLeast(38f * dp)
        val bubbleH = (item.rect.height() * 1.05f).coerceAtLeast(42f * dp)
        val left = (item.rect.centerX() - bubbleW * 0.5f).coerceIn(4f * dp, width - bubbleW - 4f * dp)
        val top = (item.rect.top - bubbleH - 4f * dp).coerceAtLeast(2f * dp)
        previewRect.set(left, top, left + bubbleW, top + bubbleH)

        keyFillPaint.color = palette.ink.toArgb()
        canvas.drawRoundRect(previewRect, cornerR, cornerR, keyFillPaint)
        keyStrokePaint.strokeWidth = 1.5f * dp
        keyStrokePaint.color = palette.accent.toArgb()
        canvas.drawRoundRect(previewRect, cornerR, cornerR, keyStrokePaint)

        val usePersian = item.spec.isPersianScript || KeyboardTextLogic.isPersianOrArabic(item.spec.label)
        labelPaint.typeface = when {
            item.spec.isEmoji -> Typeface.DEFAULT
            usePersian -> persianTypeface
            else -> pixelTypeface
        }
        labelPaint.color = palette.background.toArgb()
        labelPaint.textSize = fitTextSize(
            text = item.spec.label,
            maxWidth = previewRect.width() - 8f * dp,
            preferredSp = if (item.usePersianPaint || item.spec.isEmoji) 23f else 21f * fontScaleFactor()
        )
        labelPaint.getFontMetrics(reusableFm)
        val baseline = previewRect.centerY() - (reusableFm.ascent + reusableFm.descent) * 0.5f
        canvas.drawText(item.spec.label, previewRect.centerX(), baseline, labelPaint)
    }

    private fun openAlternatePopup(item: LaidOutKey) {
        val options = item.spec.alternates
        if (options.isEmpty()) return
        popupKey = item
        popupOptions = options
        popupSelectedIndex = 0

        val cellW = (38f * dp).coerceAtLeast(item.rect.width())
        val cellH = (42f * dp)
        val pad = 4f * dp
        val totalW = (options.size * cellW + pad * 2f).coerceAtMost(width - 8f * dp)
        val actualCellW = (totalW - pad * 2f) / options.size

        val left = (item.rect.centerX() - totalW * 0.5f).coerceIn(4f * dp, width - totalW - 4f * dp)
        val top = (item.rect.top - cellH - 8f * dp).coerceAtLeast(2f * dp)
        popupContainerRect.set(left, top, left + totalW, top + cellH + pad * 2f)

        popupRects = options.indices.map { idx ->
            val cx = left + pad + idx * actualCellW
            RectF(cx, top + pad, cx + actualCellW, top + pad + cellH)
        }
    }

    private fun drawAlternatePopup(canvas: Canvas, cornerR: Float) {
        keyFillPaint.color = palette.surface.toArgb()
        canvas.drawRoundRect(popupContainerRect, cornerR, cornerR, keyFillPaint)
        keyStrokePaint.strokeWidth = 1.8f * dp
        keyStrokePaint.color = palette.accent.toArgb()
        canvas.drawRoundRect(popupContainerRect, cornerR, cornerR, keyStrokePaint)

        popupOptions.forEachIndexed { idx, opt ->
            val r = popupRects[idx]
            val selected = idx == popupSelectedIndex
            if (selected) {
                keyFillPaint.color = palette.accent.toArgb()
                canvas.drawRoundRect(r, cornerR * 0.8f, cornerR * 0.8f, keyFillPaint)
            }
            val isFa = KeyboardTextLogic.isPersianOrArabic(opt)
            labelPaint.typeface = if (isFa) persianTypeface else pixelTypeface
            labelPaint.color = if (selected) palette.onAccent.toArgb() else palette.ink.toArgb()
            labelPaint.textSize = fitTextSize(
                text = opt,
                maxWidth = r.width() - 6f * dp,
                preferredSp = if (isFa) 19f else 17f * fontScaleFactor()
            )
            labelPaint.getFontMetrics(reusableFm)
            val baseline = r.centerY() - (reusableFm.ascent + reusableFm.descent) * 0.5f
            canvas.drawText(opt, r.centerX(), baseline, labelPaint)
        }
    }

    private fun dismissPopup() {
        popupKey = null
        popupOptions = emptyList()
        popupRects = emptyList()
        popupSelectedIndex = 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionIndex = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(actionIndex)
                val y = event.getY(actionIndex)
                val pointerId = event.getPointerId(actionIndex)

                // Fast two-thumb commit: commit held CHAR/ZWNJ, or chord held SHIFT (from OFF) onto a CHAR key
                val nextHitKey = findKeyAt(x, y)
                val previous = activeKey
                if (previous != null && popupKey == null && !isSpaceTrackpad) {
                    if (previous.spec.action == KeyAction.CHAR || previous.spec.action == KeyAction.ZWNJ) {
                        handler.removeCallbacks(longPressRunnable)
                        listener.onCharacterCommitted(previous.spec.output)
                        activeKey = null
                    } else if (previous.spec.action == KeyAction.SHIFT &&
                        runtimeState.shiftState == ShiftState.OFF &&
                        nextHitKey?.spec?.action == KeyAction.CHAR
                    ) {
                        handler.removeCallbacks(longPressRunnable)
                        listener.onActionTriggered(KeyAction.SHIFT)
                        activeKey = null
                    }
                }

                activePointerId = pointerId
                downX = x
                downY = y
                isSpaceTrackpad = false
                pixelSwipeConsumed = false
                backspaceWordDeleted = false
                backspaceRepeatFired = false
                dismissPopup()
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)

                val hitTop = findTopBarItemAt(x, y)
                if (hitTop != null && hitTop.isEnabled) {
                    activeTopItem = hitTop
                    activeKey = null
                    listener.onKeyFeedback(isAction = false)
                    invalidate()
                    return true
                }

                val hitKey = findKeyAt(x, y)
                activeTopItem = null
                activeKey = hitKey
                if (hitKey != null) {
                    listener.onKeyFeedback(isAction = hitKey.spec.isAccent)
                    when (hitKey.spec.action) {
                        KeyAction.BACKSPACE -> {
                            listener.onBackspaceTap()
                            handler.postDelayed(backspaceRepeatRunnable, 380L)
                        }
                        KeyAction.SPACE -> {
                            trackpadLastX = x
                        }
                        KeyAction.SWITCH_LANGUAGE -> {
                            handler.postDelayed(longPressRunnable, (visualConfig.longPressDelayMs + 60).toLong())
                        }
                        else -> {
                            if (hitKey.spec.alternates.isNotEmpty()) {
                                handler.postDelayed(longPressRunnable, visualConfig.longPressDelayMs.toLong())
                            }
                        }
                    }
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val ptrIdx = event.findPointerIndex(activePointerId)
                if (ptrIdx < 0) return true
                val x = event.getX(ptrIdx)
                val y = event.getY(ptrIdx)

                // 1. Dragging inside long-press alternate popup
                if (popupKey != null && popupRects.isNotEmpty()) {
                    var bestIdx = popupSelectedIndex
                    var bestDist = Float.MAX_VALUE
                    popupRects.forEachIndexed { idx, rect ->
                        val d = abs(x - rect.centerX())
                        if (d < bestDist) {
                            bestDist = d
                            bestIdx = idx
                        }
                    }
                    if (bestIdx != popupSelectedIndex) {
                        popupSelectedIndex = bestIdx
                        invalidate()
                    }
                    return true
                }

                val current = activeKey ?: return true

                // 2. Spacebar horizontal slide cursor trackpad (Shift + Space drag = text selection!)
                if (current.spec.action == KeyAction.SPACE) {
                    val totalDx = x - downX
                    if (!isSpaceTrackpad && abs(totalDx) >= 16f * dp) {
                        isSpaceTrackpad = true
                        trackpadLastX = x
                        invalidate()
                    }
                    if (isSpaceTrackpad) {
                        val stepPx = 14f * dp
                        val stepDx = x - trackpadLastX
                        if (abs(stepDx) >= stepPx) {
                            val steps = (stepDx / stepPx).toInt()
                            if (steps != 0) {
                                trackpadLastX += steps * stepPx
                                if (runtimeState.shiftState != ShiftState.OFF) {
                                    listener.onCursorSelectMove(steps)
                                } else {
                                    listener.onCursorMove(steps)
                                }
                            }
                        }
                    }
                    return true
                }

                // 2b. Horizontal swipe inside PIXEL_SYMBOLS flips emoji/symbol pages smoothly
                if (runtimeState.page == KeyboardPage.PIXEL_SYMBOLS &&
                    current.spec.action == KeyAction.CHAR &&
                    !pixelSwipeConsumed &&
                    abs(x - downX) >= 48f * dp
                ) {
                    pixelSwipeConsumed = true
                    activeKey = null
                    listener.onKeyFeedback(isAction = false)
                    if (x < downX) {
                        listener.onActionTriggered(KeyAction.PIXEL_PAGE_NEXT)
                    } else {
                        listener.onActionTriggered(KeyAction.PIXEL_PAGE_PREV)
                    }
                    invalidate()
                    return true
                }

                // 3. Backspace swipe-left to delete whole word
                if (current.spec.action == KeyAction.BACKSPACE) {
                    if (!backspaceWordDeleted && !backspaceRepeatFired && (downX - x) >= 30f * dp) {
                        backspaceWordDeleted = true
                        handler.removeCallbacks(backspaceRepeatRunnable)
                        listener.onBackspaceDeleteWord()
                        listener.onKeyFeedback(isAction = true)
                    }
                    return true
                }

                // 4. Sliding off a CHAR/ZWNJ key cancels long-press and tracks finger smoothly
                if ((current.spec.action == KeyAction.CHAR || current.spec.action == KeyAction.ZWNJ) &&
                    !current.rect.contains(x, y)
                ) {
                    handler.removeCallbacks(longPressRunnable)
                    val hovered = findKeyAt(x, y)
                    if (hovered != null && hovered !== current &&
                        (hovered.spec.action == KeyAction.CHAR || hovered.spec.action == KeyAction.ZWNJ)
                    ) {
                        activeKey = hovered
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val liftedId = event.getPointerId(actionIndex)
                if (liftedId != activePointerId) return true

                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)

                // Commit selected alternate if popup was open
                if (popupKey != null && popupOptions.isNotEmpty()) {
                    val chosen = popupOptions.getOrNull(popupSelectedIndex)
                    dismissPopup()
                    activeKey = null
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    if (chosen != null) {
                        listener.onCharacterCommitted(chosen)
                    }
                    invalidate()
                    return true
                }

                // Commit top bar item if pressed
                val topItem = activeTopItem
                if (topItem != null) {
                    activeTopItem = null
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    when {
                        topItem.dismissSuggestions -> listener.onDismissSuggestions()
                        topItem.suggestionWord != null -> listener.onSuggestionSelected(topItem.suggestionWord)
                        topItem.pixelCategory != null -> listener.onSelectPixelCategory(topItem.pixelCategory)
                        topItem.action != null -> listener.onActionTriggered(topItem.action)
                    }
                    invalidate()
                    return true
                }

                // Commit active key
                val key = activeKey
                val wasTrackpad = isSpaceTrackpad
                activeKey = null
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isSpaceTrackpad = false
                backspaceWordDeleted = false
                backspaceRepeatFired = false

                if (key != null && !pixelSwipeConsumed) {
                    when (key.spec.action) {
                        KeyAction.BACKSPACE -> Unit // Already handled on DOWN / repeat / swipe
                        KeyAction.SPACE -> if (!wasTrackpad) listener.onActionTriggered(KeyAction.SPACE)
                        KeyAction.CHAR -> if (key.spec.output.isNotEmpty()) listener.onCharacterCommitted(key.spec.output)
                        KeyAction.ZWNJ -> listener.onCharacterCommitted(key.spec.output)
                        else -> listener.onActionTriggered(key.spec.action)
                    }
                }
                pixelSwipeConsumed = false
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                clearActiveGestures()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findTopBarItemAt(x: Float, y: Float): TopBarItem? {
        return topBarItems.firstOrNull { it.rect.contains(x, y) }
    }

    private fun findKeyAt(x: Float, y: Float): LaidOutKey? {
        laidOutKeys.firstOrNull { it.rect.contains(x, y) }?.let { return it }
        // Nearest key fallback within tight key gap so taps on thin borders never miss!
        var closest: LaidOutKey? = null
        var bestDist = 18f * dp
        for (item in laidOutKeys) {
            val dx = when {
                x < item.rect.left -> item.rect.left - x
                x > item.rect.right -> x - item.rect.right
                else -> 0f
            }
            val dy = when {
                y < item.rect.top -> item.rect.top - y
                y > item.rect.bottom -> y - item.rect.bottom
                else -> 0f
            }
            val dist = dx + dy
            if (dist < bestDist) {
                bestDist = dist
                closest = item
            }
        }
        return closest
    }

    private fun fontScaleFactor(): Float = when (visualConfig.bodyFont) {
        PixelFontChoice.VT323 -> 1.18f
        PixelFontChoice.SILKSCREEN -> 0.86f
        PixelFontChoice.DOTO -> 0.96f
        PixelFontChoice.DEPARTURE_MONO -> 1.0f
    }

    private fun drawMiniPixelGridIcon(
        canvas: Canvas,
        left: Float,
        centerY: Float,
        size: Float,
        color: Int
    ) {
        iconFillPaint.color = color
        val cell = size / 3f
        val dotR = cell * 0.34f
        val top = centerY - size * 0.5f
        for (r in 0..2) {
            for (c in 0..2) {
                val cx = left + c * cell + cell * 0.5f
                val cy = top + r * cell + cell * 0.5f
                if (palette.isRetroSquare) {
                    canvas.drawRect(cx - dotR, cy - dotR, cx + dotR, cy + dotR, iconFillPaint)
                } else {
                    canvas.drawCircle(cx, cy, dotR, iconFillPaint)
                }
            }
        }
    }

    private fun drawShiftKeyIcon(
        canvas: Canvas,
        rect: RectF,
        shiftState: ShiftState,
        fgColor: Int
    ) {
        val cx = rect.centerX()
        val cy = rect.centerY() - (if (shiftState == ShiftState.CAPS_LOCK) 1.5f * dp else 0f)
        val halfW = 7.2f * dp
        val stemW = 3.2f * dp
        val topY = cy - 7.5f * dp
        val midY = cy + 0.5f * dp
        val botY = cy + 6.5f * dp

        iconPath.reset()
        iconPath.moveTo(cx, topY)
        iconPath.lineTo(cx + halfW, midY)
        iconPath.lineTo(cx + stemW, midY)
        iconPath.lineTo(cx + stemW, botY)
        iconPath.lineTo(cx - stemW, botY)
        iconPath.lineTo(cx - stemW, midY)
        iconPath.lineTo(cx - halfW, midY)
        iconPath.close()

        if (shiftState == ShiftState.OFF) {
            iconStrokePaint.color = fgColor
            iconStrokePaint.strokeWidth = 1.8f * dp
            canvas.drawPath(iconPath, iconStrokePaint)
        } else {
            iconFillPaint.color = fgColor
            canvas.drawPath(iconPath, iconFillPaint)
        }

        if (shiftState == ShiftState.CAPS_LOCK) {
            iconFillPaint.color = fgColor
            canvas.drawRect(
                cx - 6f * dp,
                botY + 2.5f * dp,
                cx + 6f * dp,
                botY + 4.3f * dp,
                iconFillPaint
            )
        }
    }

    private fun drawBackspaceKeyIcon(
        canvas: Canvas,
        rect: RectF,
        fgColor: Int
    ) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val halfW = 9.5f * dp
        val halfH = 6.2f * dp
        val tipX = cx - halfW
        val bodyLeft = cx - halfW + 5.2f * dp
        val rightX = cx + halfW

        iconPath.reset()
        iconPath.moveTo(tipX, cy)
        iconPath.lineTo(bodyLeft, cy - halfH)
        iconPath.lineTo(rightX, cy - halfH)
        iconPath.lineTo(rightX, cy + halfH)
        iconPath.lineTo(bodyLeft, cy + halfH)
        iconPath.close()

        iconStrokePaint.color = fgColor
        iconStrokePaint.strokeWidth = 1.8f * dp
        canvas.drawPath(iconPath, iconStrokePaint)

        // Crisp inner X mark
        val xCx = (bodyLeft + rightX) * 0.5f
        val xHalf = 2.8f * dp
        canvas.drawLine(xCx - xHalf, cy - xHalf, xCx + xHalf, cy + xHalf, iconStrokePaint)
        canvas.drawLine(xCx + xHalf, cy - xHalf, xCx - xHalf, cy + xHalf, iconStrokePaint)
    }

    private fun drawReturnKeyIcon(
        canvas: Canvas,
        rect: RectF,
        fgColor: Int
    ) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        iconStrokePaint.color = fgColor
        iconStrokePaint.strokeWidth = 2.0f * dp

        // Right-angle return stem
        iconPath.reset()
        iconPath.moveTo(cx + 6.5f * dp, cy - 5f * dp)
        iconPath.lineTo(cx + 6.5f * dp, cy + 2f * dp)
        iconPath.lineTo(cx - 6f * dp, cy + 2f * dp)
        canvas.drawPath(iconPath, iconStrokePaint)

        // Arrowhead pointing left
        canvas.drawLine(cx - 6f * dp, cy + 2f * dp, cx - 2.2f * dp, cy - 1.8f * dp, iconStrokePaint)
        canvas.drawLine(cx - 6f * dp, cy + 2f * dp, cx - 2.2f * dp, cy + 5.8f * dp, iconStrokePaint)
    }

    private fun fitTextSize(text: String, maxWidth: Float, preferredSp: Float): Float {
        val targetPx = (preferredSp * dp).coerceAtLeast(9f)
        labelPaint.textSize = targetPx
        val measured = labelPaint.measureText(text)
        if (measured <= maxWidth || measured <= 0f) return targetPx
        return (targetPx * (maxWidth / measured)).coerceAtLeast(8.5f * dp)
    }

    // --- TalkBack & Switch Access Virtual Accessibility Tree ---

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        if (accessibilityManager?.isTouchExplorationEnabled == true) {
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER,
                MotionEvent.ACTION_HOVER_MOVE -> {
                    val id = virtualViewIdAt(event.x, event.y)
                    updateHoveredVirtualId(id)
                    return true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    updateHoveredVirtualId(View.NO_ID)
                    return true
                }
            }
        }
        return super.dispatchHoverEvent(event)
    }

    private fun virtualViewIdAt(x: Float, y: Float): Int {
        topBarItems.forEachIndexed { idx, item ->
            if (item.rect.contains(x, y)) return idx
        }
        val offset = topBarItems.size
        laidOutKeys.forEachIndexed { idx, key ->
            if (key.rect.contains(x, y)) return offset + idx
        }
        return View.NO_ID
    }

    private fun updateHoveredVirtualId(nextId: Int) {
        if (nextId == hoveredVirtualId) return
        val prevId = hoveredVirtualId
        hoveredVirtualId = nextId
        if (nextId != View.NO_ID) {
            sendVirtualAccessibilityEvent(nextId, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        }
        if (prevId != View.NO_ID) {
            sendVirtualAccessibilityEvent(prevId, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
        }
    }

    private fun sendVirtualAccessibilityEvent(virtualViewId: Int, eventType: Int) {
        if (accessibilityManager?.isEnabled != true) return
        val parent = parent ?: return
        val ev = AccessibilityEvent.obtain(eventType)
        ev.packageName = context.packageName
        ev.className = "android.widget.Button"
        ev.setSource(this, virtualViewId)
        ev.contentDescription = descriptionForVirtualView(virtualViewId)
        parent.requestSendAccessibilityEvent(this, ev)
    }

    private fun descriptionForVirtualView(virtualViewId: Int): String {
        val topCount = topBarItems.size
        if (virtualViewId in 0 until topCount) {
            val item = topBarItems[virtualViewId]
            return when {
                item.pixelCategory != null -> "${item.pixelCategory.spokenName} tab"
                item.action == KeyAction.TOGGLE_PIXEL_PANEL -> "Pixel symbols and emoji"
                item.action == KeyAction.TOGGLE_CLIPBOARD_PANEL -> "Clipboard history drawer"
                item.action == KeyAction.CLEAR_CLIPBOARD_HISTORY -> "Clear clipboard history"
                item.action == KeyAction.PASTE_CLIPBOARD -> if (item.isEnabled) "Paste from clipboard" else "Clipboard empty"
                item.action == KeyAction.CURSOR_LEFT -> "Move cursor left"
                item.action == KeyAction.CURSOR_RIGHT -> "Move cursor right"
                item.action == KeyAction.TOGGLE_PERSIAN_DIGITS -> "Toggle Persian digits"
                item.action == KeyAction.OPEN_SETTINGS -> "Keyboard settings"
                item.action == KeyAction.SWITCH_PAGE_ALPHA -> "Back to letters"
                else -> item.label
            }
        }
        val keyIdx = virtualViewId - topCount
        val key = laidOutKeys.getOrNull(keyIdx) ?: return ""
        return when (key.spec.action) {
            KeyAction.SHIFT -> when (runtimeState.shiftState) {
                ShiftState.OFF -> "Shift"
                ShiftState.ONCE -> "Shift active"
                ShiftState.CAPS_LOCK -> "Caps lock active"
            }
            KeyAction.BACKSPACE -> "Backspace"
            KeyAction.SPACE -> "Space"
            KeyAction.ENTER -> if (key.spec.label == "↵") "Enter" else key.spec.label
            KeyAction.SWITCH_LANGUAGE -> if (runtimeState.language == KeyboardLanguage.FA) "Switch to English, long press for other keyboards" else "Switch to Persian, long press for other keyboards"
            KeyAction.ZWNJ -> "Half-space"
            KeyAction.SWITCH_PAGE_SYMBOLS_1 -> "Numbers and symbols"
            KeyAction.SWITCH_PAGE_SYMBOLS_2 -> "More symbols"
            KeyAction.SWITCH_PAGE_ALPHA -> "Letters"
            else -> key.spec.label
        }
    }

    private inner class KeyboardAccessibilityDelegate : AccessibilityDelegateCompat() {
        private val provider = object : AccessibilityNodeProviderCompat() {
            override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfoCompat? {
                if (virtualViewId == HOST_VIEW_ID) {
                    val host = AccessibilityNodeInfoCompat.obtain(this@MoonmarkKeyboardView)
                    ViewCompat.onInitializeAccessibilityNodeInfo(this@MoonmarkKeyboardView, host)
                    val total = topBarItems.size + laidOutKeys.size
                    for (id in 0 until total) {
                        host.addChild(this@MoonmarkKeyboardView, id)
                    }
                    return host
                }
                val topCount = topBarItems.size
                val rect = if (virtualViewId in 0 until topCount) {
                    topBarItems[virtualViewId].rect
                } else {
                    laidOutKeys.getOrNull(virtualViewId - topCount)?.rect ?: return null
                }
                val enabled = if (virtualViewId in 0 until topCount) {
                    topBarItems[virtualViewId].isEnabled
                } else {
                    true
                }

                val info = AccessibilityNodeInfoCompat.obtain()
                info.setSource(this@MoonmarkKeyboardView, virtualViewId)
                info.setParent(this@MoonmarkKeyboardView)
                info.packageName = context.packageName
                info.className = "android.widget.Button"
                info.contentDescription = descriptionForVirtualView(virtualViewId)
                info.isEnabled = enabled
                info.isClickable = enabled
                info.isFocusable = true
                info.isVisibleToUser = true
                tempBoundsRect.set(
                    rect.left.roundToInt(),
                    rect.top.roundToInt(),
                    rect.right.roundToInt(),
                    rect.bottom.roundToInt()
                )
                @Suppress("DEPRECATION")
                info.setBoundsInParent(tempBoundsRect)
                getLocationOnScreen(tempScreenLoc)
                tempBoundsRect.offset(tempScreenLoc[0], tempScreenLoc[1])
                info.setBoundsInScreen(tempBoundsRect)
                if (enabled) {
                    info.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
                }
                info.addAction(AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS)
                return info
            }

            override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
                if (virtualViewId == HOST_VIEW_ID) {
                    return performAccessibilityAction(action, arguments)
                }
                if (action == AccessibilityNodeInfoCompat.ACTION_CLICK) {
                    val topCount = topBarItems.size
                    if (virtualViewId in 0 until topCount) {
                        val item = topBarItems[virtualViewId]
                        if (!item.isEnabled) return false
                        listener.onKeyFeedback(isAction = false)
                        item.pixelCategory?.let { listener.onSelectPixelCategory(it) }
                        item.action?.let { listener.onActionTriggered(it) }
                        return true
                    }
                    val key = laidOutKeys.getOrNull(virtualViewId - topCount) ?: return false
                    listener.onKeyFeedback(isAction = key.spec.isAccent)
                    when (key.spec.action) {
                        KeyAction.BACKSPACE -> listener.onBackspaceTap()
                        KeyAction.CHAR, KeyAction.ZWNJ -> listener.onCharacterCommitted(key.spec.output)
                        else -> listener.onActionTriggered(key.spec.action)
                    }
                    return true
                }
                return false
            }
        }

        override fun getAccessibilityNodeProvider(host: View): AccessibilityNodeProviderCompat = provider
    }
}
