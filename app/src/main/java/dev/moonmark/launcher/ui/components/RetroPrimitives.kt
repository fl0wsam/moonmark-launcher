package dev.moonmark.launcher.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Shader
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.icon.DynamicCalendarIconContent
import dev.moonmark.launcher.icon.DynamicClockIconContent
import dev.moonmark.launcher.icon.DynamicIconKind
import dev.moonmark.launcher.icon.DynamicIconLogic
import dev.moonmark.launcher.icon.PixelGlyphArt
import dev.moonmark.launcher.icon.PixelGlyphId
import dev.moonmark.launcher.icon.PixelGlyphLibrary
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppShortcutItem
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText

@Composable
fun DotMatrixBackdrop(
    enabled: Boolean,
    density: DotGridDensity = DotGridDensity.NORMAL,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    if (!enabled) return

    val dotArgb = palette.gridDot.toArgb()
    val isSquare = palette.isRetroSquare

    // Single GPU drawRect backed by a tiny ~2KB BitmapShader tile instead of 4,000+ loop draw calls.
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val baseDp = if (isSquare) (density.spacingDp * 0.72f) else density.spacingDp
                val tilePx = baseDp.dp.toPx().roundToInt().coerceAtLeast(6)
                val dotRadius = (if (isSquare) 0.9.dp.toPx() else 1.1.dp.toPx()).coerceAtLeast(1f)
                val tileBitmap = Bitmap.createBitmap(tilePx, tilePx, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(tileBitmap)
                val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = dotArgb
                    style = AndroidPaint.Style.FILL
                }
                val center = tilePx / 2f
                if (isSquare) {
                    canvas.drawRect(
                        center - dotRadius,
                        center - dotRadius,
                        center + dotRadius,
                        center + dotRadius,
                        paint
                    )
                } else {
                    canvas.drawCircle(center, center, dotRadius, paint)
                }
                val shader = BitmapShader(tileBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                val brush = ShaderBrush(shader)
                onDrawBehind {
                    drawRect(brush = brush)
                }
            }
    )
}

@Composable
fun MonoCard(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(palette.cardCornerRadius)
    val borderWidth = if (palette.isRetroSquare) 1.5.dp else 1.dp
    val borderColor = if (emphasized) palette.borderStrong else palette.border

    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.surface,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun MonoHardwareKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    compact: Boolean = false,
    contentDescription: String? = null
) {
    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(palette.buttonCornerRadius)

    val bgColor = when {
        !enabled -> palette.surface
        accent -> palette.accent
        filled -> palette.ink
        else -> palette.surfaceElevated
    }
    val fgColor = when {
        !enabled -> palette.inkMuted
        accent -> palette.onAccent
        filled -> palette.background
        else -> palette.ink
    }
    val borderColor = when {
        !enabled -> palette.border
        accent -> palette.accent
        filled -> palette.ink
        else -> palette.borderStrong
    }
    val spokenLabel = contentDescription ?: defaultHardwareKeyDescription(label)

    Box(
        modifier = modifier
            .heightIn(min = if (compact) 34.dp else 44.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .semantics {
                role = Role.Button
                if (spokenLabel != null) {
                    this.contentDescription = spokenLabel
                }
            }
            .clickable(enabled = enabled) {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 6.dp else 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
                .forBilingualText(label),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun defaultHardwareKeyDescription(label: String): String? = when (label.trim()) {
    "::" -> "Settings"
    "CFG" -> "Settings"
    "ORD" -> "Reorder essentials"
    "REC" -> "Sort home apps by recent usage"
    "FRQ" -> "Sort home apps by smart frecency"
    "ALL" -> "Show all recently used apps"
    "PIN" -> "Manual home apps order"
    "+FLD" -> "Create folder"
    "^" -> "Move up"
    "v" -> "Move down"
    "|<" -> "Previous track"
    ">|" -> "Next track"
    "X" -> "Close"
    "DEL" -> "Delete"
    "ESC" -> "Cancel"
    "CLR" -> "Clear"
    else -> null
}

@Composable
fun DotStatusIndicator(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val palette = LocalLauncherPalette.current
    val shape = if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (active) palette.accent else palette.borderStrong)
    )
}

@Composable
fun PixelProgressBar(
    progress: Float,
    segments: Int = 14,
    modifier: Modifier = Modifier,
    accentFill: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val clamped = progress.coerceIn(0f, 1f)
    val filledCount = (clamped * segments).toInt().coerceIn(0, segments)
    val activeColor = if (accentFill) palette.accent else palette.ink
    val segShape = if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until segments) {
            val filled = i < filledCount
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (palette.isRetroSquare) 7.dp else 5.dp)
                    .clip(segShape)
                    .background(if (filled) activeColor else palette.border)
            )
        }
    }
}

@Composable
fun PixelDivider(modifier: Modifier = Modifier) {
    val palette = LocalLauncherPalette.current
    val lineColor = palette.border
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawWithCache {
                val dash = 2.5.dp.toPx()
                val gap = 3.5.dp.toPx()
                val stroke = 1.dp.toPx()
                val effect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
                onDrawBehind {
                    val y = size.height / 2f
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke,
                        pathEffect = effect
                    )
                }
            }
    )
}

@Composable
fun PixelAppIcon(
    app: AppEntry,
    iconStyle: LauncherIconStyle,
    iconCache: AppIconCache?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    showGuardedDot: Boolean = false,
    unreadCount: Int = 0,
    pixelGridSize: Int = 18,
    customGlyphName: String? = null,
    liteMode: Boolean = false,
    preferNativeMonochrome: Boolean = true,
    iconPackPackage: String = "",
    dynamicIconsEnabled: Boolean = true,
    calendarMode: CalendarDisplayMode = CalendarDisplayMode.GREGORIAN
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val shape = RoundedCornerShape(palette.iconCornerRadius)
    val inkArgb = palette.ink.toArgb()
    val bgArgb = palette.surfaceElevated.toArgb()

    val dynamicKind = remember(app.componentKey, dynamicIconsEnabled, customGlyphName, iconStyle) {
        if (dynamicIconsEnabled && customGlyphName.isNullOrBlank() && iconStyle != LauncherIconStyle.ORIGINAL) {
            DynamicIconLogic.detect(app)
        } else {
            DynamicIconKind.NONE
        }
    }

    val resolvedCustomGlyph = remember(app.componentKey, iconStyle, customGlyphName, dynamicKind) {
        if (dynamicKind != DynamicIconKind.NONE) {
            null
        } else {
            PixelGlyphId.fromNameOrNull(customGlyphName)
                ?: if (iconStyle == LauncherIconStyle.PIXEL_GLYPH) PixelGlyphLibrary.autoMatchFor(app) else null
        }
    }

    val shouldLoadBitmap = dynamicKind == DynamicIconKind.NONE &&
        resolvedCustomGlyph == null &&
        iconCache != null &&
        iconStyle != LauncherIconStyle.GLYPH_BADGE

    // Synchronous cache lookup avoids 1-frame flicker and zero-cost fast path on scroll
    val initialCached = remember(
        app.componentKey,
        iconStyle,
        inkArgb,
        bgArgb,
        palette.isDark,
        pixelGridSize,
        resolvedCustomGlyph,
        dynamicKind,
        liteMode,
        preferNativeMonochrome,
        iconPackPackage,
        iconCache
    ) {
        if (shouldLoadBitmap) {
            iconCache?.getCached(
                app = app,
                style = iconStyle,
                inkArgb = inkArgb,
                bgArgb = bgArgb,
                isDarkTheme = palette.isDark,
                pixelGridSize = pixelGridSize,
                liteMode = liteMode,
                preferNativeMonochrome = preferNativeMonochrome,
                iconPackPackage = iconPackPackage
            )
        } else {
            null
        }
    }

    var bitmap by remember(
        app.componentKey,
        iconStyle,
        inkArgb,
        bgArgb,
        palette.isDark,
        pixelGridSize,
        resolvedCustomGlyph,
        dynamicKind,
        liteMode,
        preferNativeMonochrome,
        iconPackPackage
    ) {
        mutableStateOf(initialCached)
    }

    LaunchedEffect(
        app.componentKey,
        iconStyle,
        inkArgb,
        bgArgb,
        palette.isDark,
        pixelGridSize,
        resolvedCustomGlyph,
        dynamicKind,
        liteMode,
        preferNativeMonochrome,
        iconPackPackage,
        iconCache
    ) {
        if (bitmap == null && shouldLoadBitmap) {
            bitmap = iconCache?.loadIcon(
                app = app,
                style = iconStyle,
                inkArgb = inkArgb,
                bgArgb = bgArgb,
                isDarkTheme = palette.isDark,
                pixelGridSize = pixelGridSize,
                liteMode = liteMode,
                preferNativeMonochrome = preferNativeMonochrome,
                iconPackPackage = iconPackPackage
            )
        }
    }

    val iconDescription = buildString {
        append(app.label)
        if (app.isWorkProfile) append(", work profile")
        if (unreadCount > 0) append(", $unreadCount unread")
        if (showGuardedDot) append(", guarded")
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription = iconDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(palette.surfaceElevated)
                .border(
                    width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                    color = palette.border,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            if (dynamicKind == DynamicIconKind.CALENDAR) {
                DynamicCalendarIconContent(calendarMode = calendarMode, size = size)
            } else if (dynamicKind == DynamicIconKind.CLOCK) {
                DynamicClockIconContent(size = size)
            } else if (resolvedCustomGlyph != null) {
                PixelGlyphArt(
                    glyphId = resolvedCustomGlyph,
                    size = (size.value * 0.66f).dp
                )
            } else if (loaded != null && iconStyle != LauncherIconStyle.GLYPH_BADGE) {
                Image(
                    bitmap = loaded,
                    contentDescription = app.label,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            if (iconStyle == LauncherIconStyle.PIXEL_1BIT || iconStyle == LauncherIconStyle.PIXEL_GLYPH) 6.dp
                            else 7.dp
                        ),
                    contentScale = ContentScale.Fit,
                    filterQuality = if (iconStyle == LauncherIconStyle.PIXEL_1BIT || iconStyle == LauncherIconStyle.PIXEL_GLYPH) {
                        FilterQuality.None
                    } else {
                        FilterQuality.Medium
                    }
                )
            } else {
                Text(
                    text = app.glyphCode,
                    fontFamily = if (iconStyle == LauncherIconStyle.GLYPH_BADGE) {
                        fonts.displayFamily
                    } else {
                        fonts.bodyFamily
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.34f).sp,
                    color = palette.ink,
                    maxLines = 1
                )
            }
        }

        // Bottom-Right Work Profile / Secondary Profile [W] badge
        if (app.isWorkProfile) {
            val workShape = RoundedCornerShape(2.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(1.dp)
                    .size(14.dp)
                    .clip(workShape)
                    .background(palette.ink)
                    .border(1.dp, palette.background, workShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "W",
                    fontFamily = fonts.bodyFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = palette.background,
                    maxLines = 1
                )
            }
        }

        // Top-Right Quiet Notification Dot (Signal Red)
        if (unreadCount > 0) {
            val badgeShape = if (palette.isRetroSquare) RoundedCornerShape(2.dp) else CircleShape
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(if (unreadCount > 1) 14.dp else 9.dp)
                    .clip(badgeShape)
                    .background(palette.accent)
                    .border(1.dp, palette.background, badgeShape),
                contentAlignment = Alignment.Center
            ) {
                if (unreadCount > 1) {
                    Text(
                        text = if (unreadCount > 9) "+" else unreadCount.toString(),
                        fontFamily = fonts.bodyFamily,
                        fontSize = 8.sp,
                        color = palette.onAccent,
                        maxLines = 1
                    )
                }
            }
        } else if (showGuardedDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(7.dp)
                    .clip(if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                    .background(palette.accent)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppContextMenuDialog(
    app: AppEntry,
    currentAlias: String,
    currentCustomGlyph: String,
    isPinned: Boolean,
    isAnchored: Boolean = false,
    dailyLimitMinutes: Int = 0,
    canReorderPinned: Boolean = true,
    isGuarded: Boolean,
    folders: List<HomeFolder>,
    shortcuts: List<AppShortcutItem> = emptyList(),
    hapticsEnabled: Boolean = true,
    onLaunchShortcut: (AppShortcutItem) -> Unit = {},
    onTogglePin: () -> Unit,
    onToggleAnchor: () -> Unit = {},
    onCycleDailyLimit: () -> Unit = {},
    onMovePinned: (Int) -> Unit,
    onToggleGuard: () -> Unit,
    onSetAlias: (String) -> Unit,
    onSetCustomGlyph: (String) -> Unit,
    onToggleFolderMembership: (String) -> Unit,
    onCreateFolderWithApp: () -> Unit,
    onLockInVault: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    var showRename by remember(app.componentKey) { mutableStateOf(false) }
    var aliasDraft by remember(app.componentKey, currentAlias) {
        mutableStateOf(currentAlias.ifBlank { app.label })
    }
    var showFolders by remember(app.componentKey) { mutableStateOf(false) }
    var showGlyphPicker by remember(app.componentKey) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoCard(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .combinedClickable(onClick = {}, onLongClick = {}),
            emphasized = true,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DotStatusIndicator(active = true, size = 9.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (currentAlias.ifBlank { app.label }).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (currentAlias.isNotBlank()) "${app.label} // ${app.packageName}" else app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Native Android App Shortcuts (LauncherApps dynamic + manifest shortcuts)
                if (shortcuts.isNotEmpty()) {
                    Text(
                        text = strings.appShortcutsHeader,
                        style = MaterialTheme.typography.labelSmall.forBilingualText(strings.appShortcutsHeader),
                        color = palette.inkMuted
                    )
                    shortcuts.forEach { sc ->
                        MonoHardwareKey(
                            label = ">> ${sc.label.uppercase()}",
                            onClick = { onLaunchShortcut(sc) },
                            compact = true,
                            hapticsEnabled = hapticsEnabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PixelDivider()
                }

                MonoHardwareKey(
                    label = if (isPinned) strings.removeFromEssentials else strings.pinToEssentials,
                    onClick = onTogglePin,
                    modifier = Modifier.fillMaxWidth(),
                    filled = !isPinned,
                    hapticsEnabled = hapticsEnabled
                )

                MonoHardwareKey(
                    label = if (isAnchored) strings.unanchorFromTop else strings.anchorToTop,
                    onClick = onToggleAnchor,
                    modifier = Modifier.fillMaxWidth(),
                    filled = isAnchored,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )

                if (isPinned && canReorderPinned) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoHardwareKey(
                            label = strings.moveEarlier,
                            onClick = { onMovePinned(-1) },
                            modifier = Modifier.weight(1f),
                            compact = true,
                            hapticsEnabled = hapticsEnabled
                        )
                        MonoHardwareKey(
                            label = strings.moveLater,
                            onClick = { onMovePinned(1) },
                            modifier = Modifier.weight(1f),
                            compact = true,
                            hapticsEnabled = hapticsEnabled
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonoHardwareKey(
                        label = strings.btnAlias,
                        onClick = { showRename = !showRename },
                        filled = showRename,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                    MonoHardwareKey(
                        label = strings.btnIcon,
                        onClick = { showGlyphPicker = !showGlyphPicker },
                        filled = showGlyphPicker || currentCustomGlyph.isNotBlank(),
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                    MonoHardwareKey(
                        label = strings.btnFolder,
                        onClick = { showFolders = !showFolders },
                        filled = showFolders,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = showGlyphPicker) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(palette.iconCornerRadius))
                            .background(palette.background)
                            .border(1.dp, palette.border, RoundedCornerShape(palette.iconCornerRadius))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "16x16 PIXEL GLYPH [32]",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                            if (currentCustomGlyph.isNotBlank()) {
                                MonoHardwareKey(
                                    label = "AUTO",
                                    onClick = {
                                        onSetCustomGlyph("")
                                        showGlyphPicker = false
                                    },
                                    compact = true,
                                    hapticsEnabled = hapticsEnabled
                                )
                            }
                        }
                        PixelGlyphId.entries.chunked(4).forEach { rowGlyphs ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowGlyphs.forEach { glyph ->
                                    val selected = currentCustomGlyph == glyph.name
                                    val gShape = RoundedCornerShape(palette.iconCornerRadius)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(gShape)
                                            .background(if (selected) palette.surfaceElevated else palette.surface)
                                            .border(
                                                if (selected) 1.5.dp else 1.dp,
                                                if (selected) palette.accent else palette.border,
                                                gShape
                                            )
                                            .clickable {
                                                onSetCustomGlyph(glyph.name)
                                                showGlyphPicker = false
                                            }
                                            .padding(vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        PixelGlyphArt(glyphId = glyph, size = 24.dp)
                                        Text(
                                            text = glyph.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.accent else palette.inkMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showRename) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val shape = RoundedCornerShape(palette.iconCornerRadius)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.borderStrong, shape)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = aliasDraft,
                                onValueChange = { aliasDraft = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                                cursorBrush = SolidColor(palette.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val clean = aliasDraft.trim()
                                        onSetAlias(if (clean.equals(app.label, ignoreCase = true)) "" else clean)
                                        showRename = false
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        MonoHardwareKey(
                            label = "SAVE",
                            onClick = {
                                val clean = aliasDraft.trim()
                                onSetAlias(if (clean.equals(app.label, ignoreCase = true)) "" else clean)
                                showRename = false
                            },
                            accent = true,
                            compact = true,
                            hapticsEnabled = hapticsEnabled
                        )
                        if (currentAlias.isNotBlank()) {
                            MonoHardwareKey(
                                label = "RST",
                                onClick = {
                                    onSetAlias("")
                                    showRename = false
                                },
                                compact = true,
                                hapticsEnabled = hapticsEnabled
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showFolders) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        folders.forEach { folder ->
                            val inside = app.componentKey in folder.componentKeys
                            MonoHardwareKey(
                                label = if (inside) "[X] ${folder.title}" else "[ ] ADD TO ${folder.title}",
                                onClick = { onToggleFolderMembership(folder.id) },
                                accent = inside,
                                compact = true,
                                hapticsEnabled = hapticsEnabled,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        MonoHardwareKey(
                            label = "+ CREATE NEW 2x2 FOLDER WITH APP",
                            onClick = onCreateFolderWithApp,
                            filled = true,
                            compact = true,
                            hapticsEnabled = hapticsEnabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                MonoHardwareKey(
                    label = if (isGuarded) strings.removeFrictionGuard else strings.requireFrictionCode,
                    onClick = onToggleGuard,
                    modifier = Modifier.fillMaxWidth(),
                    accent = isGuarded,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = if (dailyLimitMinutes > 0) "${strings.dailyLimitPrefix} ${dailyLimitMinutes}M" else strings.dailyLimitOff,
                    onClick = onCycleDailyLimit,
                    modifier = Modifier.fillMaxWidth(),
                    accent = dailyLimitMinutes > 0,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = strings.hideFromList,
                    onClick = onHide,
                    modifier = Modifier.fillMaxWidth(),
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = strings.lockInVault,
                    onClick = onLockInVault,
                    modifier = Modifier.fillMaxWidth(),
                    hapticsEnabled = hapticsEnabled
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonoHardwareKey(
                        label = strings.btnAppInfo,
                        onClick = onAppInfo,
                        modifier = Modifier.weight(1f),
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                    if (!app.isSystemApp) {
                        MonoHardwareKey(
                            label = strings.btnUninstall,
                            onClick = onUninstall,
                            modifier = Modifier.weight(1f),
                            compact = true,
                            hapticsEnabled = hapticsEnabled
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            MonoHardwareKey(
                label = strings.btnClose,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }
    }
}
