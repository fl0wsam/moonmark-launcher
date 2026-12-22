package dev.moonmark.launcher.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.domain.SpotlightCommandMatch
import dev.moonmark.launcher.domain.SpotlightSearchEngine
import dev.moonmark.launcher.domain.TabletLayoutLogic
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.model.AppCategory
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.HabitLogic
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelAppIcon
import dev.moonmark.launcher.ui.components.PixelDivider
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    state: LauncherUiState,
    iconCache: AppIconCache?,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusConsumed: () -> Unit,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit,
    onWebSearch: (String) -> Unit = {},
    onMapsSearch: (String) -> Unit = {},
    onPlayStoreSearch: (String) -> Unit = {},
    onDialContact: (String) -> Unit = {},
    onSmsContact: (String) -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    onToggleWorkProfilePaused: () -> Unit = {},
    onExecuteCommand: (SpotlightCommandMatch) -> Unit = {},
    onToggleChecklistItem: (String) -> Unit = {},
    onToggleHabitToday: (String) -> Unit = {},
    onLaunchPinnedShortcut: (PinnedShortcutEntry) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    val haptics = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val config = LocalConfiguration.current
    val layout = remember(config.screenWidthDp, config.screenHeightDp, settings.essentialsColumns) {
        TabletLayoutLogic.compute(config.screenWidthDp, config.screenHeightDp, settings.essentialsColumns)
    }
    val drawerCols = layout.drawerColumns
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var scrubbingLetter by remember { mutableStateOf<Char?>(null) }
    var selectedCategory by remember { mutableStateOf(AppCategory.ALL) }
    val nowMs = remember(state.drawerApps.size) { System.currentTimeMillis() }

    LaunchedEffect(state.requestDrawerSearchFocus) {
        if (state.requestDrawerSearchFocus) {
            runCatching { focusRequester.requestFocus() }
            onSearchFocusConsumed()
        }
    }

    val mathResult = remember(state.drawerSearchQuery) {
        SpotlightSearchEngine.evaluateMathExpression(state.drawerSearchQuery)
    }
    val unitResult = remember(state.drawerSearchQuery) {
        SpotlightSearchEngine.evaluateUnitConversion(state.drawerSearchQuery)
    }
    val dateResult = remember(state.drawerSearchQuery) {
        SpotlightSearchEngine.evaluateDateConversion(state.drawerSearchQuery)
    }
    val commandMatches = remember(state.drawerSearchQuery) {
        SpotlightSearchEngine.matchCommands(state.drawerSearchQuery)
    }
    val matchedShortcuts = remember(state.drawerSearchQuery, settings.pinnedShortcuts) {
        SpotlightSearchEngine.matchPinnedShortcuts(settings.pinnedShortcuts, state.drawerSearchQuery)
    }
    val matchedTasks = remember(state.drawerSearchQuery, settings.checklistItems) {
        SpotlightSearchEngine.matchChecklistItems(settings.checklistItems, state.drawerSearchQuery)
    }
    val matchedHabits = remember(state.drawerSearchQuery, settings.habits) {
        SpotlightSearchEngine.matchHabits(settings.habits, state.drawerSearchQuery)
    }

    val recentApps = remember(state.drawerApps, settings.recentAppKeys) {
        val byKey = state.drawerApps.associateBy { it.componentKey }
        settings.recentAppKeys.mapNotNull { byKey[it] }.take(6)
    }

    val hasNewApps = remember(state.drawerApps, nowMs) {
        state.drawerApps.any { it.isRecentlyInstalled(nowMs) }
    }
    val hasWorkApps = remember(state.drawerApps) {
        state.drawerApps.any { it.isWorkProfile }
    }

    val availableCategories = remember(recentApps.size, hasNewApps, hasWorkApps, state.drawerApps) {
        buildList {
            add(AppCategory.ALL)
            if (recentApps.isNotEmpty()) add(AppCategory.RECENT)
            if (hasNewApps) add(AppCategory.NEW)
            if (hasWorkApps) add(AppCategory.WORK)
            listOf(
                AppCategory.SOCIAL,
                AppCategory.MEDIA,
                AppCategory.TOOLS,
                AppCategory.PRODUCTIVITY,
                AppCategory.GAMES
            ).forEach { cat ->
                if (state.drawerApps.any { it.category == cat }) add(cat)
            }
        }
    }

    val displayedApps = remember(state.drawerApps, state.drawerSearchQuery, selectedCategory, settings.recentAppKeys, nowMs) {
        if (state.drawerSearchQuery.isNotBlank()) {
            state.drawerApps
        } else {
            AppFilterLogic.filterByCategory(
                apps = state.drawerApps,
                category = selectedCategory,
                recentKeys = settings.recentAppKeys,
                nowMs = nowMs
            )
        }
    }

    val displayedSections = remember(displayedApps, settings.appAliases) {
        AppFilterLogic.groupBySection(displayedApps, aliases = settings.appAliases)
    }

    val sectionIndexMap = remember(displayedSections, drawerCols, recentApps.size, selectedCategory) {
        val map = LinkedHashMap<Char, Int>()
        var cursor = if (selectedCategory == AppCategory.ALL && recentApps.isNotEmpty()) 1 else 0
        for (section in displayedSections) {
            map[section.letter] = cursor
            val rowCount = (section.apps.size + drawerCols - 1) / drawerCols
            cursor += 1 + rowCount
        }
        map
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.TopCenter
    ) {
        DotMatrixBackdrop(
            enabled = settings.showPixelGridOverlay,
            density = settings.dotGridDensity
        )

        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    DotStatusIndicator(active = true, size = 8.dp)
                    val drawerHdr = "${strings.spotlightHeader} [${displayedApps.size}]"
                    Text(
                        text = drawerHdr,
                        style = MaterialTheme.typography.titleMedium.forBilingualText(drawerHdr),
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.hasWorkProfile) {
                        MonoHardwareKey(
                            label = if (state.isWorkProfilePaused) "WORK: OFF" else "WORK: ON",
                            onClick = onToggleWorkProfilePaused,
                            accent = state.isWorkProfilePaused,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                    MonoHardwareKey(
                        label = strings.btnHomeClose,
                        onClick = onClose,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
            }

            // Universal Spotlight Search Input
            val searchShape = RoundedCornerShape(palette.iconCornerRadius)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(searchShape)
                    .background(palette.surface)
                    .border(
                        width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                        color = palette.borderStrong,
                        shape = searchShape
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = ">",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accent
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.drawerSearchQuery.isEmpty()) {
                        Text(
                            text = strings.spotlightPlaceholder,
                            style = MaterialTheme.typography.bodyLarge.forBilingualText(strings.spotlightPlaceholder),
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = state.drawerSearchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge
                            .forBilingualText(state.drawerSearchQuery)
                            .copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (state.drawerSearchQuery.isBlank()) return@KeyboardActions
                                val firstCmd = commandMatches.firstOrNull()
                                if (firstCmd != null) {
                                    onExecuteCommand(firstCmd)
                                    return@KeyboardActions
                                }
                                val firstApp = state.drawerApps.firstOrNull()
                                if (firstApp != null) {
                                    onAppClick(firstApp)
                                } else {
                                    onWebSearch(state.drawerSearchQuery)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                if (state.drawerSearchQuery.isNotEmpty()) {
                    Text(
                        text = strings.btnClear,
                        style = MaterialTheme.typography.labelMedium.forBilingualText(strings.btnClear),
                        color = palette.accentText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onSearchQueryChange("") }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // Category Filter Chips (when not actively typing a search query)
            if (state.drawerSearchQuery.isBlank() && availableCategories.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCategories.forEach { cat ->
                        MonoHardwareKey(
                            label = cat.shortCode,
                            onClick = { selectedCategory = cat },
                            filled = selectedCategory == cat,
                            accent = cat == AppCategory.NEW && selectedCategory == cat,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            PixelDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Main Spotlight / A-Z List + Scrubber Rail
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isSearching = state.drawerSearchQuery.isNotBlank()
                val showScrubber = !isSearching && selectedCategory == AppCategory.ALL && displayedSections.size > 3

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = if (showScrubber) 28.dp else 0.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSearching) {
                        // 0. Quick Slash Commands (/torch, /lock, /focus 25, /theme lunar, /vault, /mute, /dial, /update, /wifi, /bt, /timer)
                        if (commandMatches.isNotEmpty()) {
                            item(key = "spotlight_cmd_hdr") {
                                val cmdHdr = "${strings.spotlightCommandsHeader} [${commandMatches.size}]"
                                Text(
                                    text = cmdHdr,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(cmdHdr),
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = commandMatches,
                                key = { "cmd_${it.id.name}" }
                            ) { match ->
                                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.surfaceElevated)
                                        .border(1.dp, palette.accent, rowShape)
                                        .clickable { onExecuteCommand(match) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (match.argument.isNotBlank()) {
                                                "${match.id.command} ${match.argument.uppercase()} // ${match.id.title}"
                                            } else {
                                                "${match.id.command} // ${match.id.title}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = match.id.description.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    MonoHardwareKey(
                                        label = strings.btnRun,
                                        onClick = { onExecuteCommand(match) },
                                        accent = true,
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                }
                            }
                        }

                        // 1. Live Calculator Card (suppressed when query is an explicit calendar date like 1405/01/01 or 2026-12-19)
                        if (mathResult != null && dateResult == null) {
                            item(key = "spotlight_calc") {
                                MonoCard(emphasized = true, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "CALC // ${mathResult.expression}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkMuted
                                            )
                                            Text(
                                                text = "= ${mathResult.formattedValue}",
                                                fontFamily = fonts.displayFamily,
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = palette.accent
                                            )
                                        }
                                        MonoHardwareKey(
                                            label = "COPY",
                                            onClick = {
                                                clipboard.setText(AnnotatedString(mathResult.formattedValue))
                                            },
                                            filled = true,
                                            compact = true,
                                            hapticsEnabled = settings.hapticsEnabled
                                        )
                                    }
                                }
                            }
                        }

                        // 1b. Offline Unit Converter Card
                        if (unitResult != null) {
                            item(key = "spotlight_unit") {
                                MonoCard(emphasized = true, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "UNIT // ${unitResult.inputLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkMuted
                                            )
                                            Text(
                                                text = "= ${unitResult.outputValue} ${unitResult.outputUnit}",
                                                fontFamily = fonts.displayFamily,
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = palette.accent
                                            )
                                        }
                                        MonoHardwareKey(
                                            label = "COPY",
                                            onClick = {
                                                clipboard.setText(AnnotatedString("${unitResult.outputValue} ${unitResult.outputUnit}"))
                                            },
                                            filled = true,
                                            compact = true,
                                            hapticsEnabled = settings.hapticsEnabled
                                        )
                                    }
                                }
                            }
                        }

                        // 1c. Shamsi <-> Gregorian Date Converter Card
                        if (dateResult != null) {
                            item(key = "spotlight_date") {
                                MonoCard(emphasized = true, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "CAL // ${dateResult.inputLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkMuted
                                            )
                                            Text(
                                                text = dateResult.primaryOutput,
                                                fontFamily = fonts.displayFamily,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.accent
                                            )
                                            Text(
                                                text = dateResult.secondaryOutput,
                                                style = MaterialTheme.typography.labelSmall.forBilingualText(dateResult.secondaryOutput),
                                                color = palette.inkMuted
                                            )
                                        }
                                        MonoHardwareKey(
                                            label = "COPY",
                                            onClick = {
                                                clipboard.setText(AnnotatedString(dateResult.primaryOutput))
                                            },
                                            filled = true,
                                            compact = true,
                                            hapticsEnabled = settings.hapticsEnabled
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Contact Matches (if READ_CONTACTS granted)
                        if (state.contactSearchMatches.isNotEmpty()) {
                            item(key = "spotlight_contacts_hdr") {
                                Text(
                                    text = "CONTACTS [${state.contactSearchMatches.size}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = state.contactSearchMatches,
                                key = { "contact_${it.id}" }
                            ) { contact ->
                                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, rowShape)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val contactName = contact.displayName.uppercase()
                                        Text(
                                            text = contactName,
                                            style = MaterialTheme.typography.titleSmall.forBilingualText(contactName),
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.phoneNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkMuted
                                        )
                                    }
                                    MonoHardwareKey(
                                        label = "CALL",
                                        onClick = { onDialContact(contact.phoneNumber) },
                                        filled = true,
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                    MonoHardwareKey(
                                        label = "SMS",
                                        onClick = { onSmsContact(contact.phoneNumber) },
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                }
                            }
                        }

                        // 2b. Internal Spotlight: Pinned Shortcuts, Checklist Tasks, and Habits
                        if (matchedShortcuts.isNotEmpty()) {
                            item(key = "spotlight_shortcuts_hdr") {
                                val hdr = "${strings.spotlightShortcutsHeader} [${matchedShortcuts.size}]"
                                Text(
                                    text = hdr,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(hdr),
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = matchedShortcuts,
                                key = { "sp_sc_${it.id}" }
                            ) { sc ->
                                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, rowShape)
                                        .clickable {
                                            onLaunchPinnedShortcut(sc)
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = ">> ${sc.label.uppercase()}",
                                        style = MaterialTheme.typography.titleSmall.forBilingualText(sc.label),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MonoHardwareKey(
                                        label = strings.btnRun,
                                        onClick = {
                                            onLaunchPinnedShortcut(sc)
                                            onClose()
                                        },
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                }
                            }
                        }

                        if (matchedTasks.isNotEmpty()) {
                            item(key = "spotlight_tasks_hdr") {
                                val hdr = "${strings.spotlightTasksHeader} [${matchedTasks.size}]"
                                Text(
                                    text = hdr,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(hdr),
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = matchedTasks,
                                key = { "sp_task_${it.id}" }
                            ) { task ->
                                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, rowShape)
                                        .clickable { onToggleChecklistItem(task.id) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (task.completed) "[X]" else "[ ]",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (task.completed) palette.accent else palette.ink
                                    )
                                    Text(
                                        text = task.text,
                                        style = MaterialTheme.typography.bodyMedium.forBilingualText(task.text),
                                        color = if (task.completed) palette.inkMuted else palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (matchedHabits.isNotEmpty()) {
                            item(key = "spotlight_habits_hdr") {
                                val hdr = "${strings.spotlightHabitsHeader} [${matchedHabits.size}]"
                                Text(
                                    text = hdr,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(hdr),
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = matchedHabits,
                                key = { "sp_habit_${it.id}" }
                            ) { habit ->
                                val today = java.time.LocalDate.now()
                                val doneToday = HabitLogic.isCompletedOn(habit, today)
                                val streak = HabitLogic.currentStreak(habit, today)
                                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.surface)
                                        .border(1.dp, if (doneToday) palette.accent else palette.border, rowShape)
                                        .clickable { onToggleHabitToday(habit.id) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DotStatusIndicator(active = doneToday, size = 7.dp)
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.bodyMedium.forBilingualText(habit.title),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (doneToday) "✓ ${streak}D" else "+1D",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (doneToday) palette.accentText else palette.inkMuted
                                    )
                                }
                            }
                        }

                        // 3. Matching Apps (fuzzy + acronym + Persian keyboard rescue!)
                        if (displayedApps.isNotEmpty()) {
                            val searchRows = displayedApps.chunked(drawerCols)
                            items(
                                items = searchRows,
                                key = { row -> "srch_${row.first().componentKey}" }
                            ) { rowApps ->
                                DrawerAppRowGroup(
                                    rowApps = rowApps,
                                    columns = drawerCols,
                                    state = state,
                                    iconCache = iconCache,
                                    nowMs = nowMs,
                                    onAppClick = onAppClick,
                                    onAppLongClick = onAppLongClick
                                )
                            }
                        }

                        // 4. Universal Web / Maps / Play Store quick actions
                        item(key = "spotlight_actions") {
                            MonoCard(contentPadding = PaddingValues(12.dp)) {
                                val extHdr = "${strings.spotlightExternalPrefix} // \"${state.drawerSearchQuery.trim().uppercase()}\""
                                Text(
                                    text = extHdr,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(extHdr),
                                    color = palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MonoHardwareKey(
                                        label = strings.btnWeb,
                                        onClick = { onWebSearch(state.drawerSearchQuery) },
                                        filled = displayedApps.isEmpty(),
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MonoHardwareKey(
                                        label = strings.btnMaps,
                                        onClick = { onMapsSearch(state.drawerSearchQuery) },
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MonoHardwareKey(
                                        label = strings.btnPlay,
                                        onClick = { onPlayStoreSearch(state.drawerSearchQuery) },
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (!state.hasContactsPermission) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    MonoHardwareKey(
                                        label = strings.btnEnableContacts,
                                        onClick = onRequestContactsPermission,
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else if (displayedApps.isEmpty()) {
                        item(key = "empty_category") {
                            MonoCard(contentPadding = PaddingValues(18.dp)) {
                                val emptyTxt = "${strings.noAppsInCategoryPrefix} ${selectedCategory.displayName}"
                                Text(
                                    text = emptyTxt,
                                    style = MaterialTheme.typography.labelLarge.forBilingualText(emptyTxt),
                                    color = palette.inkMuted
                                )
                            }
                        }
                    } else {
                        // Recent Apps Quick Strip at top of ALL view
                        if (selectedCategory == AppCategory.ALL && recentApps.isNotEmpty()) {
                            item(key = "recent_apps_strip") {
                                MonoCard(contentPadding = PaddingValues(10.dp)) {
                                    Text(
                                        text = strings.recentQuickLaunch,
                                        style = MaterialTheme.typography.labelSmall.forBilingualText(strings.recentQuickLaunch),
                                        color = palette.inkMuted
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val focusLockActive = state.isFocusLockActive
                                        recentApps.forEach { app ->
                                            val guarded = FrictionGateLogic.shouldRequireFriction(
                                                componentKey = app.componentKey,
                                                settings = settings,
                                                focusLockActive = focusLockActive,
                                                effectiveModeOverride = state.effectivePolicy.effectiveFrictionMode
                                            )
                                            val unread = if (settings.showNotificationDots) {
                                                state.notifications.countsByPackage[app.packageName] ?: 0
                                            } else {
                                                0
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .width(56.dp)
                                                    .combinedClickable(
                                                        onClick = { onAppClick(app) },
                                                        onLongClick = { onAppLongClick(app) }
                                                    ),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                PixelAppIcon(
                                                    app = app,
                                                    iconStyle = settings.iconStyle,
                                                    iconCache = iconCache,
                                                    size = 42.dp,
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
                                                val recentLabel = settings.displayLabelFor(app).uppercase()
                                                Text(
                                                    text = recentLabel,
                                                    style = MaterialTheme.typography.labelSmall.forBilingualText(recentLabel),
                                                    color = palette.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (selectedCategory == AppCategory.RECENT || selectedCategory == AppCategory.NEW) {
                            val flatRows = displayedApps.chunked(drawerCols)
                            items(
                                items = flatRows,
                                key = { row -> "cat_${selectedCategory.name}_${row.first().componentKey}" }
                            ) { rowApps ->
                                DrawerAppRowGroup(
                                    rowApps = rowApps,
                                    columns = drawerCols,
                                    state = state,
                                    iconCache = iconCache,
                                    nowMs = nowMs,
                                    onAppClick = onAppClick,
                                    onAppLongClick = onAppLongClick
                                )
                            }
                        } else {
                            displayedSections.forEach { section ->
                                item(key = "section_${selectedCategory.name}_${section.letter}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 10.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${section.letter}",
                                            fontFamily = fonts.displayFamily,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = palette.accent
                                        )
                                        PixelDivider(modifier = Modifier.weight(1f))
                                    }
                                }
                                val sectionRows = section.apps.chunked(drawerCols)
                                items(
                                    items = sectionRows,
                                    key = { row -> "${selectedCategory.name}_${section.letter}_${row.first().componentKey}" }
                                ) { rowApps ->
                                    DrawerAppRowGroup(
                                        rowApps = rowApps,
                                        columns = drawerCols,
                                        state = state,
                                        iconCache = iconCache,
                                        nowMs = nowMs,
                                        onAppClick = onAppClick,
                                        onAppLongClick = onAppLongClick
                                    )
                                }
                            }
                        }
                    }
                }

                if (showScrubber) {
                    val letters = remember(displayedSections) {
                        displayedSections.map { it.letter }
                    }
                    AlphabetScrubberRail(
                        letters = letters,
                        activeLetter = scrubbingLetter,
                        onSelectLetter = { letter ->
                            if (scrubbingLetter != letter) {
                                scrubbingLetter = letter
                                if (settings.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                sectionIndexMap[letter]?.let { idx ->
                                    coroutineScope.launch {
                                        listState.scrollToItem(idx)
                                    }
                                }
                            }
                        },
                        onScrubEnd = { scrubbingLetter = null },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(end = 4.dp, top = 12.dp, bottom = 12.dp)
                    )
                }

                scrubbingLetter?.let { activeChar ->
                    MonoCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(92.dp),
                        emphasized = true,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeChar.toString(),
                                fontFamily = fonts.displayFamily,
                                style = MaterialTheme.typography.displayLarge,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerAppRowGroup(
    rowApps: List<AppEntry>,
    columns: Int,
    state: LauncherUiState,
    iconCache: AppIconCache?,
    nowMs: Long,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit
) {
    if (columns <= 1) {
        val app = rowApps.first()
        DrawerAppRow(
            app = app,
            state = state,
            iconCache = iconCache,
            isNew = app.isRecentlyInstalled(nowMs),
            onClick = { onAppClick(app) },
            onLongClick = { onAppLongClick(app) }
        )
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rowApps.forEach { app ->
            DrawerAppRow(
                app = app,
                state = state,
                iconCache = iconCache,
                isNew = app.isRecentlyInstalled(nowMs),
                onClick = { onAppClick(app) },
                onLongClick = { onAppLongClick(app) },
                modifier = Modifier.weight(1f)
            )
        }
        repeat((columns - rowApps.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppRow(
    app: AppEntry,
    state: LauncherUiState,
    iconCache: AppIconCache?,
    isNew: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val haptics = LocalHapticFeedback.current
    val isPinned = app.componentKey in settings.pinnedComponents
    val focusLockActive = state.isFocusLockActive
    val requiresFriction = FrictionGateLogic.shouldRequireFriction(
        componentKey = app.componentKey,
        settings = settings,
        focusLockActive = focusLockActive,
        effectiveModeOverride = state.effectivePolicy.effectiveFrictionMode
    )
    val unreadCount = if (settings.showNotificationDots) state.notifications.countsByPackage[app.packageName] ?: 0 else 0
    val displayLabel = settings.displayLabelFor(app)
    val rowShape = RoundedCornerShape(palette.iconCornerRadius)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(palette.surface)
            .border(
                width = if (palette.isRetroSquare) 1.dp else 0.75.dp,
                color = palette.border,
                shape = rowShape
            )
            .combinedClickable(
                onClick = {
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
                onLongClick = {
                    if (settings.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onLongClick()
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelAppIcon(
            app = app,
            iconStyle = settings.iconStyle,
            iconCache = iconCache,
            size = 38.dp,
            showGuardedDot = false,
            unreadCount = unreadCount,
            pixelGridSize = settings.pixelIconGridSize,
            customGlyphName = settings.customAppGlyphs[app.componentKey],
            liteMode = settings.litePerformanceMode,
            preferNativeMonochrome = settings.preferNativeMonochromeIcons,
            iconPackPackage = settings.selectedIconPackPackage,
            dynamicIconsEnabled = settings.dynamicIconsEnabled,
            calendarMode = settings.calendarDisplayMode
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayLabel,
                style = MaterialTheme.typography.titleSmall.forBilingualText(displayLabel),
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isNew) {
            Text(
                text = "[NEW]",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentText
            )
        }
        if (isPinned) {
            Text(
                text = "[PIN]",
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink
            )
        }
        if (requiresFriction) {
            Text(
                text = "[CODE]",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentText
            )
        }
    }
}

@Composable
private fun AlphabetScrubberRail(
    letters: List<Char>,
    activeLetter: Char?,
    onSelectLetter: (Char) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    var railHeightPx by remember { mutableStateOf(1) }

    Column(
        modifier = modifier
            .width(24.dp)
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val fraction = (offset.y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
                        val idx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onSelectLetter(letters[idx])
                    },
                    onVerticalDrag = { change, _ ->
                        val fraction = (change.position.y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
                        val idx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onSelectLetter(letters[idx])
                    },
                    onDragEnd = onScrubEnd,
                    onDragCancel = onScrubEnd
                )
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letters.forEach { letter ->
            val selected = letter == activeLetter
            Text(
                text = letter.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) palette.accent else palette.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectLetter(letter)
                        onScrubEnd()
                    }
            )
        }
    }
}
