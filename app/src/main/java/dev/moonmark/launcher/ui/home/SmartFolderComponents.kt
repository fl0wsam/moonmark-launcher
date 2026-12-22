package dev.moonmark.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.service.NotificationDigestSnapshot
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelAppIcon
import dev.moonmark.launcher.ui.components.PixelDivider

@Composable
fun FolderGlyphArt(
    glyph: FolderGlyph,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val palette = LocalLauncherPalette.current
    val grid = folderGlyphMatrix(glyph)

    Canvas(modifier = modifier.size(size)) {
        val cells = 7
        val cellW = this.size.width / cells
        val cellH = this.size.height / cells
        val pad = cellW * 0.14f

        for (y in 0 until cells) {
            val row = grid[y]
            for (x in 0 until cells) {
                val ch = row[x]
                if (ch == '.') continue
                val color = if (ch == '!') palette.accent else palette.ink
                if (palette.isRetroSquare) {
                    drawRect(
                        color = color,
                        topLeft = Offset(x * cellW + pad, y * cellH + pad),
                        size = Size(cellW - pad * 2f, cellH - pad * 2f)
                    )
                } else {
                    drawCircle(
                        color = color,
                        radius = cellW * 0.36f,
                        center = Offset(x * cellW + cellW / 2f, y * cellH + cellH / 2f)
                    )
                }
            }
        }
    }
}

private fun folderGlyphMatrix(glyph: FolderGlyph): List<String> = when (glyph) {
    FolderGlyph.GRID -> listOf(
        "##...##",
        "##...##",
        ".......",
        "...!...",
        ".......",
        "##...##",
        "##...##"
    )

    FolderGlyph.COMM -> listOf(
        ".#####.",
        "#.....#",
        "#.!.!.#",
        "#.....#",
        ".###.##",
        "...#...",
        "..#...."
    )

    FolderGlyph.WORK -> listOf(
        "..###..",
        "..#.#..",
        "#######",
        "#..!..#",
        "#.....#",
        "#######",
        "......."
    )

    FolderGlyph.MEDIA -> listOf(
        ".#.....",
        ".##....",
        ".###...",
        ".###!..",
        ".###...",
        ".##....",
        ".#....."
    )

    FolderGlyph.TOOLS -> listOf(
        "...#...",
        ".#.!#..",
        "..###..",
        "###.###",
        "..###..",
        ".#.#.#.",
        "...#..."
    )

    FolderGlyph.FINANCE -> listOf(
        ".....!.",
        "....##.",
        "...###.",
        "..####.",
        ".#####.",
        "######.",
        "......."
    )

    FolderGlyph.STAR -> listOf(
        "...!...",
        "...#...",
        ".#####.",
        "..###..",
        "..#.#..",
        ".#...#.",
        "......."
    )

    FolderGlyph.LOCK -> listOf(
        "..###..",
        ".#...#.",
        ".#...#.",
        "#######",
        "###!###",
        "#######",
        "......."
    )
}

/**
 * Enlarged 2x2 Smart Folder:
 * First 3 apps launch directly in 1 tap; 4th slot expands the full folder & editor.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EnlargedFolderCard(
    folder: HomeFolder,
    apps: List<AppEntry>,
    settings: LauncherSettings,
    iconCache: AppIconCache?,
    unreadCounts: Map<String, Int>,
    focusLockActive: Boolean,
    effectiveFrictionMode: FrictionMode? = null,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onOpenFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(palette.cardCornerRadius)
    val totalUnread = if (settings.showNotificationDots) {
        apps.sumOf { unreadCounts[it.packageName] ?: 0 }
    } else {
        0
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceElevated)
            .border(
                width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                color = palette.borderStrong,
                shape = shape
            )
            .clickable(onClick = onOpenFolder)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                FolderGlyphArt(glyph = folder.glyph, size = 16.dp)
                Text(
                    text = folder.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (totalUnread > 0) {
                DotStatusIndicator(active = true, size = 7.dp)
            } else {
                Text(
                    text = "[${apps.size}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }

        val firstThree = apps.take(3)
        val remainingCount = (apps.size - 3).coerceAtLeast(0)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FolderQuickAppCell(
                    app = firstThree.getOrNull(0),
                    settings = settings,
                    iconCache = iconCache,
                    unreadCounts = unreadCounts,
                    focusLockActive = focusLockActive,
                    effectiveFrictionMode = effectiveFrictionMode,
                    onClick = onLaunchApp,
                    onLongClick = onLongPressApp,
                    onEmptyClick = onOpenFolder,
                    modifier = Modifier.weight(1f)
                )
                FolderQuickAppCell(
                    app = firstThree.getOrNull(1),
                    settings = settings,
                    iconCache = iconCache,
                    unreadCounts = unreadCounts,
                    focusLockActive = focusLockActive,
                    effectiveFrictionMode = effectiveFrictionMode,
                    onClick = onLaunchApp,
                    onLongClick = onLongPressApp,
                    onEmptyClick = onOpenFolder,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FolderQuickAppCell(
                    app = firstThree.getOrNull(2),
                    settings = settings,
                    iconCache = iconCache,
                    unreadCounts = unreadCounts,
                    focusLockActive = focusLockActive,
                    effectiveFrictionMode = effectiveFrictionMode,
                    onClick = onLaunchApp,
                    onLongClick = onLongPressApp,
                    onEmptyClick = onOpenFolder,
                    modifier = Modifier.weight(1f)
                )

                // 4th slot opens full folder modal & settings
                val slotShape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(slotShape)
                        .background(palette.surface)
                        .border(1.dp, palette.border, slotShape)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (remainingCount > 0) {
                                "Open ${folder.title} folder, $remainingCount more apps"
                            } else {
                                "Open ${folder.title} folder"
                            }
                        }
                        .clickable {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onOpenFolder()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (remainingCount > 0) "+$remainingCount" else "::",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (remainingCount > 0) palette.accentText else palette.inkMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderQuickAppCell(
    app: AppEntry?,
    settings: LauncherSettings,
    iconCache: AppIconCache?,
    unreadCounts: Map<String, Int>,
    focusLockActive: Boolean,
    effectiveFrictionMode: FrictionMode? = null,
    onClick: (AppEntry) -> Unit,
    onLongClick: (AppEntry) -> Unit,
    onEmptyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val slotShape = RoundedCornerShape(palette.iconCornerRadius)

    if (app == null) {
        Box(
            modifier = modifier
                .height(48.dp)
                .clip(slotShape)
                .background(palette.surface)
                .border(1.dp, palette.border, slotShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Add app to folder"
                }
                .clickable(onClick = onEmptyClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
        }
        return
    }

    val guarded = FrictionGateLogic.shouldRequireFriction(
        componentKey = app.componentKey,
        settings = settings,
        focusLockActive = focusLockActive,
        effectiveModeOverride = effectiveFrictionMode
    )
    val unread = if (settings.showNotificationDots) unreadCounts[app.packageName] ?: 0 else 0

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(slotShape)
            .combinedClickable(
                onClick = {
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick(app)
                },
                onLongClick = {
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onLongClick(app)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        PixelAppIcon(
            app = app,
            iconStyle = settings.iconStyle,
            iconCache = iconCache,
            size = 46.dp,
            showGuardedDot = guarded,
            unreadCount = unread,
            pixelGridSize = settings.pixelIconGridSize,
            customGlyphName = settings.customAppGlyphs[app.componentKey],
            liteMode = settings.litePerformanceMode,
            preferNativeMonochrome = settings.preferNativeMonochromeIcons,
            iconPackPackage = settings.selectedIconPackPackage,
            dynamicIconsEnabled = settings.dynamicIconsEnabled,
            calendarMode = settings.calendarDisplayMode
        )
    }
}

/**
 * Compact 1x1 Smart Folder tile with custom pixel cover glyph.
 */
@Composable
fun CompactFolderTile(
    folder: HomeFolder,
    appCount: Int,
    unreadCount: Int,
    hapticsEnabled: Boolean,
    onOpenFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val tileShape = RoundedCornerShape(palette.iconCornerRadius)

    Column(
        modifier = modifier
            .clip(tileShape)
            .clickable {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onOpenFolder()
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .background(palette.surfaceElevated)
                    .border(
                        width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                        color = palette.borderStrong,
                        shape = tileShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                FolderGlyphArt(glyph = folder.glyph, size = 26.dp)
            }
            if (unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(8.dp)
                        .clip(if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                        .background(palette.accent)
                )
            }
        }
        val compactTitle = "${folder.title} [$appCount]"
        Text(
            text = compactTitle,
            style = MaterialTheme.typography.labelSmall.forBilingualText(compactTitle),
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Full-featured Smart Folder modal: launch apps, rename folder, cycle pixel glyph,
 * switch 1x1 vs 2x2 Enlarged, add/remove apps, or delete folder.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderModalOverlay(
    folder: HomeFolder,
    folderApps: List<AppEntry>,
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    iconCache: AppIconCache?,
    unreadCounts: Map<String, Int>,
    focusLockActive: Boolean,
    effectiveFrictionMode: FrictionMode? = null,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onUpdateFolder: (HomeFolder) -> Unit,
    onToggleAppInFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    var editMode by remember(folder.id) { mutableStateOf(folderApps.isEmpty()) }
    var draftTitle by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    var pickerQuery by remember { mutableStateOf("") }
    var confirmDelete by remember(folder.id) { mutableStateOf(false) }

    fun commitTitleIfChanged() {
        val cleaned = draftTitle.trim().uppercase()
        if (cleaned.isNotBlank() && cleaned != folder.title) {
            onUpdateFolder(folder.copy(title = cleaned))
        }
    }

    fun dismissSaving() {
        commitTitleIfChanged()
        onDismiss()
    }

    BackHandler(enabled = true) {
        dismissSaving()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(onClick = ::dismissSaving)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoCard(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .combinedClickable(onClick = {}, onLongClick = {}),
            emphasized = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(palette.iconCornerRadius))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.borderStrong, RoundedCornerShape(palette.iconCornerRadius))
                            .semantics {
                                role = Role.Button
                                contentDescription = "Cycle folder icon, current ${folder.glyph.label}"
                            }
                            .clickable {
                                val allGlyphs = FolderGlyph.entries
                                val next = allGlyphs[(allGlyphs.indexOf(folder.glyph) + 1) % allGlyphs.size]
                                onUpdateFolder(folder.copy(glyph = next))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        FolderGlyphArt(glyph = folder.glyph, size = 22.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${folderApps.size} APPS // ${if (folder.isEnlarged) "2x2 ENLARGED" else "1x1 COMPACT"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonoHardwareKey(
                        label = if (editMode) "DONE" else "EDIT",
                        onClick = {
                            if (editMode) {
                                commitTitleIfChanged()
                                confirmDelete = false
                            }
                            editMode = !editMode
                        },
                        filled = editMode,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "X",
                        onClick = ::dismissSaving,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        contentDescription = "Close folder"
                    )
                }
            }

            // Edit controls
            AnimatedVisibility(visible = editMode) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shape = RoundedCornerShape(palette.iconCornerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.borderStrong, shape)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        BasicTextField(
                            value = draftTitle,
                            onValueChange = { draftTitle = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitTitleIfChanged() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonoHardwareKey(
                            label = if (folder.isEnlarged) "SIZE: 2x2" else "SIZE: 1x1",
                            onClick = { onUpdateFolder(folder.copy(isEnlarged = !folder.isEnlarged)) },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = "ICON: ${folder.glyph.label}",
                            onClick = {
                                val allGlyphs = FolderGlyph.entries
                                val next = allGlyphs[(allGlyphs.indexOf(folder.glyph) + 1) % allGlyphs.size]
                                onUpdateFolder(folder.copy(glyph = next))
                            },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = if (confirmDelete) "CONFIRM?" else "DEL",
                            onClick = {
                                if (confirmDelete) {
                                    onDeleteFolder(folder.id)
                                } else {
                                    confirmDelete = true
                                }
                            },
                            accent = true,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            contentDescription = if (confirmDelete) "Confirm delete folder" else "Delete folder"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(12.dp))

            if (!editMode) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (folderApps.isEmpty()) {
                        Text(
                            text = "EMPTY FOLDER. TAP EDIT TO ADD APPS.",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp)
                        )
                    } else {
                        folderApps.chunked(4).forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowApps.forEach { app ->
                                    val guarded = FrictionGateLogic.shouldRequireFriction(
                                        componentKey = app.componentKey,
                                        settings = settings,
                                        focusLockActive = focusLockActive,
                                        effectiveModeOverride = effectiveFrictionMode
                                    )
                                    val unread = if (settings.showNotificationDots) unreadCounts[app.packageName] ?: 0 else 0
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(palette.iconCornerRadius))
                                            .combinedClickable(
                                                onClick = {
                                                    if (settings.hapticsEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    onLaunchApp(app)
                                                },
                                                onLongClick = { onLongPressApp(app) }
                                            )
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        PixelAppIcon(
                                            app = app,
                                            iconStyle = settings.iconStyle,
                                            iconCache = iconCache,
                                            size = 48.dp,
                                            showGuardedDot = guarded,
                                            unreadCount = unread,
                                            pixelGridSize = settings.pixelIconGridSize,
                                            customGlyphName = settings.customAppGlyphs[app.componentKey],
                                            liteMode = settings.litePerformanceMode,
                                            preferNativeMonochrome = settings.preferNativeMonochromeIcons,
                                            iconPackPackage = settings.selectedIconPackPackage,
                                            dynamicIconsEnabled = settings.dynamicIconsEnabled,
                                            calendarMode = settings.calendarDisplayMode
                                        )
                                        Text(
                                            text = settings.displayLabelFor(app).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                repeat(4 - rowApps.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                // Searchable LazyColumn multi-select app picker (selected apps sorted first)
                val searchShape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(searchShape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, searchShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (pickerQuery.isEmpty()) {
                        Text(
                            text = "> FILTER APPS TO ADD / REMOVE...",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    BasicTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val memberSet = remember(folder.componentKeys) { folder.componentKeys.toSet() }
                val candidates = remember(allApps, pickerQuery, settings.appAliases, memberSet) {
                    val q = pickerQuery.trim().lowercase()
                    allApps.filter { app ->
                        q.isEmpty() ||
                            settings.displayLabelFor(app).lowercase().contains(q) ||
                            app.normalizedLabel.contains(q)
                    }.sortedByDescending { it.componentKey in memberSet }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.componentKey }) { app ->
                        val inside = app.componentKey in memberSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(palette.iconCornerRadius))
                                .background(if (inside) palette.surfaceElevated else palette.background)
                                .border(
                                    1.dp,
                                    if (inside) palette.accent else palette.border,
                                    RoundedCornerShape(palette.iconCornerRadius)
                                )
                                .clickable { onToggleAppInFolder(folder.id, app.componentKey) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = settings.displayLabelFor(app).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (inside) "[ IN ]" else "[ + ]",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (inside) palette.accentText else palette.inkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm batch Notification Digest overlay (quiet unread summary).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotificationDigestOverlay(
    digest: NotificationDigestSnapshot,
    hasNotificationAccess: Boolean,
    hapticsEnabled: Boolean,
    mutedPackages: Set<String> = emptySet(),
    onOpenPackage: (String) -> Unit,
    onClearPackage: (List<String>) -> Unit = {},
    onClearAll: () -> Unit = {},
    onToggleMutePackage: (String, Boolean) -> Unit = { _, _ -> },
    onGrantAccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val strings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoCard(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .combinedClickable(onClick = {}, onLongClick = {}),
            emphasized = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    DotStatusIndicator(active = digest.totalUnread > 0, size = 9.dp)
                    val digestHeader = "${strings.quietDigestTitle} // ${digest.totalUnread}"
                    Text(
                        text = digestHeader,
                        fontFamily = if (strings.isPersian) fonts.bodyFamily else fonts.displayFamily,
                        style = MaterialTheme.typography.titleMedium.forBilingualText(digestHeader),
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasNotificationAccess && digest.summaries.isNotEmpty()) {
                        MonoHardwareKey(
                            label = strings.btnClearAll,
                            onClick = onClearAll,
                            compact = true,
                            hapticsEnabled = hapticsEnabled
                        )
                    }
                    MonoHardwareKey(
                        label = "X",
                        onClick = onDismiss,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        contentDescription = "Close digest"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(12.dp))

            if (!hasNotificationAccess) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.grantNotificationAccessDesc,
                        style = MaterialTheme.typography.labelSmall.forBilingualText(strings.grantNotificationAccessDesc),
                        color = palette.inkMuted
                    )
                    MonoHardwareKey(
                        label = strings.btnGrantNotificationAccess,
                        onClick = onGrantAccess,
                        accent = true,
                        modifier = Modifier.fillMaxWidth(),
                        hapticsEnabled = hapticsEnabled
                    )
                }
            } else if (digest.summaries.isEmpty()) {
                Text(
                    text = strings.allClearDigest,
                    style = MaterialTheme.typography.labelMedium.forBilingualText(strings.allClearDigest),
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    digest.summaries.forEach { summary ->
                        val shape = RoundedCornerShape(palette.iconCornerRadius)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.border, shape)
                                .clickable { onOpenPackage(summary.packageName) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DotStatusIndicator(active = true, size = 7.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val appLabelUp = summary.appLabel.uppercase()
                                    Text(
                                        text = appLabelUp,
                                        style = MaterialTheme.typography.labelLarge.forBilingualText(appLabelUp),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = "[${summary.count}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accentText
                                    )
                                }
                                if (summary.latestTitle.isNotBlank()) {
                                    Text(
                                        text = summary.latestTitle,
                                        style = MaterialTheme.typography.labelSmall.forBilingualText(summary.latestTitle),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (summary.latestPreview.isNotBlank()) {
                                    Text(
                                        text = summary.latestPreview,
                                        style = MaterialTheme.typography.labelSmall.forBilingualText(summary.latestPreview),
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            MonoHardwareKey(
                                label = strings.btnMute,
                                onClick = { onToggleMutePackage(summary.packageName, true) },
                                compact = true,
                                hapticsEnabled = hapticsEnabled
                            )
                            if (summary.notificationKeys.isNotEmpty()) {
                                MonoHardwareKey(
                                    label = "X",
                                    onClick = { onClearPackage(summary.notificationKeys) },
                                    compact = true,
                                    hapticsEnabled = hapticsEnabled,
                                    contentDescription = "Dismiss notifications for ${summary.appLabel}"
                                )
                            }
                        }
                    }
                }
            }

            if (mutedPackages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                PixelDivider()
                Spacer(modifier = Modifier.height(8.dp))
                val mutedHdr = "${strings.mutedInDigestHeader} [${mutedPackages.size}]"
                Text(
                    text = mutedHdr,
                    style = MaterialTheme.typography.labelSmall.forBilingualText(mutedHdr),
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    mutedPackages.sorted().take(6).forEach { pkg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pkg.substringAfterLast('.').uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            MonoHardwareKey(
                                label = strings.btnUnmute,
                                onClick = { onToggleMutePackage(pkg, false) },
                                compact = true,
                                hapticsEnabled = hapticsEnabled
                            )
                        }
                    }
                }
            }
        }
    }
}
