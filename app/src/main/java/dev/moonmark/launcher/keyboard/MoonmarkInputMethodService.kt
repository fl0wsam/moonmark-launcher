package dev.moonmark.launcher.keyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.text.BreakIterator
import dev.moonmark.launcher.MainActivity
import dev.moonmark.launcher.audio.RetroSoundEngine
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.paletteFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * MOONMARK System Keyboard (InputMethodService).
 * Automatically mirrors the active MOONMARK theme, Work/Night scheduled profile,
 * pixel typography, contrast, dot-matrix backdrop, haptics, and retro key SFX across all apps.
 */
class MoonmarkInputMethodService : InputMethodService(), KeyboardViewListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settingsRepo by lazy { SettingsRepository(applicationContext) }
    private val soundEngine by lazy { RetroSoundEngine(applicationContext) }
    private val cachedVibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private var settingsJob: Job? = null
    private var latestSettings: LauncherSettings = LauncherSettings()
    private var hasSeededLanguage: Boolean = false
    private var keyboardView: MoonmarkKeyboardView? = null
    private var runtimeState: KeyboardRuntimeState = KeyboardRuntimeState()
    private var currentImeAction: Int = EditorInfo.IME_ACTION_NONE
    private var currentNoEnterAction: Boolean = false
    private var isPasswordEditor: Boolean = false
    private var isInputViewVisible: Boolean = false
    private var manualShiftActive: Boolean = false
    private var cachedClipAvailable: Boolean = false
    private var clipboardManager: ClipboardManager? = null

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (isInputViewVisible) {
            cachedClipAvailable = !readClipboardText().isNullOrBlank()
            refreshKeyState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        runCatching { clipboardManager?.addPrimaryClipChangedListener(clipChangedListener) }
        settingsJob = scope.launch {
            settingsRepo.settingsFlow.collectLatest { settings ->
                latestSettings = settings
                if (!hasSeededLanguage) {
                    hasSeededLanguage = true
                    runtimeState = runtimeState.copy(
                        language = settings.keyboardDefaultLanguage
                    )
                }
                runtimeState = runtimeState.copy(
                    showNumberRow = settings.keyboardShowNumberRow,
                    persianDigitsEnabled = settings.keyboardPersianDigits,
                    enterLabel = KeyboardTextLogic.formatEnterLabel(
                        if (currentNoEnterAction) EditorInfo.IME_ACTION_NONE else currentImeAction,
                        runtimeState.language
                    )
                )
                refreshKeyboardAppearance()
            }
        }
    }

    override fun onCreateInputView(): View {
        val view = MoonmarkKeyboardView(this, this)
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val mandatoryBottom = insets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom
            val tappableBottom = insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
            val resolved = computeSafeBottomInsetPx(maxOf(navBottom, mandatoryBottom, tappableBottom))
            (v as? MoonmarkKeyboardView)?.setBottomSystemInset(resolved)
            insets
        }
        view.setBottomSystemInset(computeSafeBottomInsetPx(0))
        keyboardView = view
        refreshKeyboardAppearance()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        isInputViewVisible = true
        if (!hasSeededLanguage) {
            syncLanguageFromSubtype(
                runCatching {
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.currentInputMethodSubtype
                }.getOrNull()
            )
        }
        configureForEditor(info)
        cachedClipAvailable = !readClipboardText().isNullOrBlank()
        keyboardView?.let { ViewCompat.requestApplyInsets(it) }
        refreshKeyboardAppearance()
    }

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        if (syncLanguageFromSubtype(newSubtype)) {
            refreshKeyState()
        }
    }

    private fun syncLanguageFromSubtype(subtype: InputMethodSubtype?): Boolean {
        val locale = subtype?.locale?.lowercase().orEmpty()
        if (locale.isBlank()) return false
        val target = if (locale.startsWith("fa")) KeyboardLanguage.FA else KeyboardLanguage.EN
        hasSeededLanguage = true
        if (target == runtimeState.language) return false
        runtimeState = runtimeState.copy(
            language = target,
            shiftState = ShiftState.OFF,
            enterLabel = KeyboardTextLogic.formatEnterLabel(
                if (currentNoEnterAction) EditorInfo.IME_ACTION_NONE else currentImeAction,
                target
            )
        )
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Hardware keyboard Ctrl+Space toggles EN <-> FA cleanly on tablets/external keyboards
        if (keyCode == KeyEvent.KEYCODE_SPACE && event?.isCtrlPressed == true) {
            onActionTriggered(KeyAction.SWITCH_LANGUAGE)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * On Android 15/16 edge-to-edge IME windows (targetSdk >= 35), navigationBars().bottom
     * reports the gesture pill (~24dp) while InputMethodService's own dismiss/globe affordance
     * bar (v + 🌐) occupies ~48dp at the bottom. Guaranteeing a 48dp floor whenever edge-to-edge
     * or a bottom inset is active prevents system icons from overlapping the bottom key row.
     */
    private fun computeSafeBottomInsetPx(reportedInsetPx: Int): Int {
        val dp = resources.displayMetrics.density.coerceAtLeast(1f)
        val systemNavBarHeight = runCatching {
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) resources.getDimensionPixelSize(id) else 0
        }.getOrDefault(0)
        val imeBarFloor = maxOf(systemNavBarHeight, (48f * dp).toInt())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM || reportedInsetPx > 0) {
            maxOf(reportedInsetPx, imeBarFloor)
        } else {
            reportedInsetPx
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        isInputViewVisible = false
        manualShiftActive = false
        keyboardView?.clearActiveGestures()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (!manualShiftActive && runtimeState.page == KeyboardPage.ALPHA && runtimeState.shiftState != ShiftState.CAPS_LOCK) {
            updateAutoCapState()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            soundEngine.release()
        }
    }

    override fun onDestroy() {
        isInputViewVisible = false
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipChangedListener) }
        settingsJob?.cancel()
        scope.cancel()
        soundEngine.release()
        keyboardView = null
        super.onDestroy()
    }

    private fun configureForEditor(info: EditorInfo?) {
        val inputType = info?.inputType ?: InputType.TYPE_CLASS_TEXT
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        currentImeAction = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        currentNoEnterAction = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0

        val isNumericField = inputClass == InputType.TYPE_CLASS_NUMBER ||
            inputClass == InputType.TYPE_CLASS_PHONE ||
            inputClass == InputType.TYPE_CLASS_DATETIME

        val isNumericPassword = inputClass == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

        isPasswordEditor = isNumericPassword ||
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD

        val isSensitiveOrCode = isPasswordEditor ||
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_URI

        val fieldSupportsCap = inputClass == InputType.TYPE_CLASS_TEXT && !isSensitiveOrCode
        val targetPage = if (isNumericField) KeyboardPage.NUMERIC else KeyboardPage.ALPHA
        val forceAsciiNumeric = isNumericField
        manualShiftActive = false

        runtimeState = runtimeState.copy(
            page = targetPage,
            showNumberRow = latestSettings.keyboardShowNumberRow,
            persianDigitsEnabled = latestSettings.keyboardPersianDigits,
            forceAsciiNumeric = forceAsciiNumeric,
            enterLabel = KeyboardTextLogic.formatEnterLabel(
                if (currentNoEnterAction) EditorInfo.IME_ACTION_NONE else currentImeAction,
                runtimeState.language
            ),
            fieldSupportsAutoCap = fieldSupportsCap,
            shiftState = ShiftState.OFF,
            lastShiftTapMs = 0L
        )
        updateAutoCapState()
    }

    private fun updateAutoCapState() {
        if (runtimeState.page != KeyboardPage.ALPHA) return
        if (runtimeState.shiftState == ShiftState.CAPS_LOCK) return
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        val shouldCap = KeyboardTextLogic.shouldAutoCapitalize(
            textBeforeCursor = before,
            language = runtimeState.language,
            autoCapEnabled = latestSettings.keyboardAutoCapitalize,
            fieldSupportsCap = runtimeState.fieldSupportsAutoCap
        )
        val nextShift = if (shouldCap) ShiftState.ONCE else ShiftState.OFF
        if (nextShift != runtimeState.shiftState) {
            runtimeState = runtimeState.copy(shiftState = nextShift)
            refreshKeyState()
        }
    }

    private fun refreshKeyState() {
        keyboardView?.applyRuntimeState(runtimeState, cachedClipAvailable)
    }

    private fun refreshKeyboardAppearance() {
        val now = LocalTime.now()
        val policy = FocusScheduleLogic.resolveEffectivePolicy(
            settings = latestSettings,
            minuteOfDay = now.hour * 60 + now.minute,
            isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(applicationContext)
        )
        val visual = KeyboardVisualConfig(
            themeId = policy.effectiveThemeId,
            contrast = latestSettings.displayContrast,
            bodyFont = latestSettings.bodyFont,
            dotDensity = latestSettings.dotGridDensity,
            heightPreset = latestSettings.keyboardHeightPreset,
            showDotBackdrop = latestSettings.keyboardShowDotBackdrop,
            liteMode = latestSettings.litePerformanceMode
        )

        keyboardView?.applyConfig(visual, runtimeState, cachedClipAvailable)

        // Blend system navigation bar seamlessly with MOONMARK theme
        val palette = paletteFor(visual.themeId, visual.contrast)
        window?.window?.let { win ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isNavigationBarContrastEnforced = false
            }
            @Suppress("DEPRECATION")
            win.navigationBarColor = palette.background.toArgb()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                win.insetsController?.setSystemBarsAppearance(
                    if (palette.isDark) 0 else mask,
                    mask
                )
            } else {
                @Suppress("DEPRECATION")
                val flags = win.decorView.systemUiVisibility
                @Suppress("DEPRECATION")
                win.decorView.systemUiVisibility = if (palette.isDark) {
                    flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                } else {
                    flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                }
            }
        }
    }

    // --- KeyboardViewListener callbacks ---

    override fun onKeyFeedback(isAction: Boolean) {
        if (latestSettings.keyboardSoundEnabled) {
            soundEngine.playKeyClick(true)
        }
        if (latestSettings.keyboardHapticsEnabled) {
            performKeyHaptic(strong = isAction)
        }
    }

    override fun onCharacterCommitted(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        val nextShift = KeyboardTextLogic.shiftAfterCharacterCommitted(runtimeState.shiftState)
        if (nextShift != runtimeState.shiftState) {
            manualShiftActive = false
            runtimeState = runtimeState.copy(shiftState = nextShift, lastShiftTapMs = 0L)
            refreshKeyState()
        }
    }

    override fun onActionTriggered(action: KeyAction) {
        val ic = currentInputConnection
        val nowMs = SystemClock.uptimeMillis()

        when (action) {
            KeyAction.SHIFT -> {
                val next = KeyboardTextLogic.nextShiftState(
                    current = runtimeState.shiftState,
                    lastTapMs = runtimeState.lastShiftTapMs,
                    nowMs = nowMs
                )
                manualShiftActive = next == ShiftState.ONCE
                runtimeState = runtimeState.copy(shiftState = next, lastShiftTapMs = nowMs)
                refreshKeyState()
            }

            KeyAction.SPACE -> {
                if (ic != null) {
                    val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
                    if (runtimeState.fieldSupportsAutoCap &&
                        KeyboardTextLogic.shouldConvertDoubleSpaceToPeriod(
                            textBeforeCursor = before,
                            language = runtimeState.language,
                            lastSpaceTapMs = runtimeState.lastSpaceTapMs,
                            nowMs = nowMs
                        )
                    ) {
                        ic.beginBatchEdit()
                        try {
                            ic.deleteSurroundingText(1, 0)
                            ic.commitText(". ", 1)
                        } finally {
                            ic.endBatchEdit()
                        }
                        runtimeState = runtimeState.copy(lastSpaceTapMs = 0L)
                        manualShiftActive = false
                        updateAutoCapState()
                    } else {
                        ic.commitText(" ", 1)
                        runtimeState = runtimeState.copy(lastSpaceTapMs = nowMs)
                        manualShiftActive = false
                        updateAutoCapState()
                    }
                }
            }

            KeyAction.ENTER -> {
                if (ic != null) {
                    val handled = !currentNoEnterAction &&
                        currentImeAction != EditorInfo.IME_ACTION_NONE &&
                        currentImeAction != EditorInfo.IME_ACTION_UNSPECIFIED &&
                        ic.performEditorAction(currentImeAction)
                    if (!handled) {
                        ic.commitText("\n", 1)
                        updateAutoCapState()
                    }
                }
            }

            KeyAction.SWITCH_LANGUAGE -> {
                val nextLang = if (runtimeState.language == KeyboardLanguage.EN) {
                    KeyboardLanguage.FA
                } else {
                    KeyboardLanguage.EN
                }
                runtimeState = runtimeState.copy(
                    language = nextLang,
                    page = if (runtimeState.page == KeyboardPage.NUMERIC) KeyboardPage.NUMERIC else KeyboardPage.ALPHA,
                    shiftState = ShiftState.OFF,
                    enterLabel = KeyboardTextLogic.formatEnterLabel(
                        if (currentNoEnterAction) EditorInfo.IME_ACTION_NONE else currentImeAction,
                        nextLang
                    )
                )
                updateAutoCapState()
                refreshKeyState()
            }

            KeyAction.SWITCH_PAGE_ALPHA -> {
                runtimeState = runtimeState.copy(page = KeyboardPage.ALPHA, shiftState = ShiftState.OFF)
                updateAutoCapState()
                refreshKeyState()
            }

            KeyAction.SWITCH_PAGE_SYMBOLS_1 -> {
                runtimeState = runtimeState.copy(page = KeyboardPage.SYMBOLS_1)
                refreshKeyState()
            }

            KeyAction.SWITCH_PAGE_SYMBOLS_2 -> {
                runtimeState = runtimeState.copy(page = KeyboardPage.SYMBOLS_2)
                refreshKeyState()
            }

            KeyAction.TOGGLE_PIXEL_PANEL -> {
                val nextPage = if (runtimeState.page == KeyboardPage.PIXEL_SYMBOLS) {
                    KeyboardPage.ALPHA
                } else {
                    KeyboardPage.PIXEL_SYMBOLS
                }
                runtimeState = runtimeState.copy(page = nextPage)
                refreshKeyState()
            }

            KeyAction.TOGGLE_PERSIAN_DIGITS -> {
                runtimeState = runtimeState.copy(persianDigitsEnabled = !runtimeState.persianDigitsEnabled)
                refreshKeyState()
            }

            KeyAction.CURSOR_LEFT -> onCursorMove(-1)
            KeyAction.CURSOR_RIGHT -> onCursorMove(1)

            KeyAction.PASTE_CLIPBOARD -> {
                val text = readClipboardText()
                if (!text.isNullOrEmpty() && ic != null) {
                    ic.commitText(text, 1)
                }
            }

            KeyAction.OPEN_SETTINGS -> {
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
                }
                runCatching { startActivity(intent) }
            }

            KeyAction.CHAR, KeyAction.ZWNJ, KeyAction.BACKSPACE -> Unit
        }
    }

    override fun onBackspaceTap() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            // Read enough trailing UTF-16 code units to handle variation selectors, flags & long ZWJ emoji sequences
            val rawBefore = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
            val before = if (rawBefore.isNotEmpty() && Character.isLowSurrogate(rawBefore[0])) {
                rawBefore.substring(1)
            } else {
                rawBefore
            }
            if (before.isEmpty()) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            } else {
                val bi = BreakIterator.getCharacterInstance()
                bi.setText(before)
                val end = bi.last()
                val prev = bi.previous()
                val deleteCount = if (prev != BreakIterator.DONE && end > prev) (end - prev) else 1
                ic.deleteSurroundingText(deleteCount, 0)
            }
        }
        manualShiftActive = false
        updateAutoCapState()
    }

    override fun onBackspaceDeleteWord() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            manualShiftActive = false
            updateAutoCapState()
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val len = KeyboardTextLogic.computeWordDeleteLength(before)
        if (len > 0) {
            ic.deleteSurroundingText(len, 0)
            manualShiftActive = false
            updateAutoCapState()
        }
    }

    override fun onCursorMove(delta: Int) {
        if (delta == 0) return
        val keyCode = if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        val steps = kotlin.math.abs(delta).coerceAtMost(8)
        repeat(steps) {
            sendDownUpKeyEvents(keyCode)
        }
        if (latestSettings.keyboardHapticsEnabled) {
            performKeyHaptic(strong = false)
        }
    }

    override fun onSelectPixelCategory(category: PixelSymbolCategory) {
        if (runtimeState.pixelCategory != category) {
            runtimeState = runtimeState.copy(pixelCategory = category)
            refreshKeyState()
        }
    }

    override fun onSwitchToNextIme() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToNextInputMethod(false)
            } else {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                @Suppress("DEPRECATION")
                imm?.showInputMethodPicker()
            }
        }
    }

    private fun readClipboardText(): String? {
        if (isPasswordEditor || !isInputViewVisible) return null
        return runCatching {
            val cm = clipboardManager ?: getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            val desc = cm.primaryClipDescription
            val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
            if (desc?.extras?.getBoolean(sensitiveKey, false) == true) {
                return null
            }
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            clip.getItemAt(0).coerceToText(applicationContext)?.toString()?.take(2000)
        }.getOrNull()
    }

    private fun performKeyHaptic(strong: Boolean) {
        runCatching {
            val vibrator = cachedVibrator ?: return
            if (!vibrator.hasVibrator()) return
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(
                    if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                )
            } else {
                val durationMs = if (strong) 15L else 8L
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        }
    }
}
