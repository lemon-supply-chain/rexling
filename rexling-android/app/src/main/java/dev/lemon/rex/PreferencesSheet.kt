package dev.lemon.rex

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

internal enum class PreferencesPage {
    ROOT,
    GENERAL,
    TERMINAL,
    KEYBOARD,
}

private data class SearchableSettingEntry(
    val keywords: String,
    val render: @Composable () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreferencesSheet(
    onAppearance: () -> Unit,
    onFont: () -> Unit,
    onAlerts: () -> Unit,
    onAbout: () -> Unit,
    onClose: () -> Unit,
    shortcutGesture: ControlShortcutGesture = ControlShortcutGesture.HOLD,
    onShortcutGesture: (ControlShortcutGesture) -> Unit = {},
    onNeovim: () -> Unit = {},
    arrowJoystickEnabled: Boolean = true,
    onArrowJoystick: (Boolean) -> Unit = {},
    enterSubmits: Boolean = false,
    onEnterSubmits: (Boolean) -> Unit = {},
    separateSendAndNewline: Boolean = false,
    onSeparateSendAndNewline: (Boolean) -> Unit = {},
    hideKeyboardAfterSending: Boolean = false,
    onHideKeyboardAfterSending: (Boolean) -> Unit = {},
    toolbarWithKeyboardOnly: Boolean = false,
    onToolbarWithKeyboardOnly: (Boolean) -> Unit = {},
    toolbarSystemColors: Boolean = false,
    onToolbarSystemColors: (Boolean) -> Unit = {},
    paneLayouts: Map<PaneOrientation, Boolean> = emptyMap(),
    paneOrientation: PaneOrientation = currentPaneOrientation(),
    onPaneLayout: (PaneOrientation, Boolean) -> Unit = { _, _ -> },
    tabLayouts: Map<TabWidthClass, TabBarLayout> = emptyMap(),
    tabWidth: Pair<TabWidthClass, Int> = TabWidthClass.NARROW to 0,
    onTabLayout: (TabWidthClass, TabBarLayout) -> Unit = { _, _ -> },
    floatingTabs: Boolean = false,
    onFloatingTabs: (Boolean) -> Unit = {},
    compactHeaderMode: CompactHeaderMode = CompactHeaderMode.NEVER,
    onCompactHeaderMode: (CompactHeaderMode) -> Unit = {},
    immersiveStatusBar: Boolean = false,
    onImmersiveStatusBar: (Boolean) -> Unit = {},
    codexTitleAttention: Boolean = false,
    onCodexTitleAttention: (Boolean) -> Unit = {},
    frostedEffectsEnabled: Boolean = true,
    onFrostedEffects: (Boolean) -> Unit = {},
    minimizeFloatingPanes: Boolean = false,
    onMinimizeFloatingPanes: (Boolean) -> Unit = {},
    onNetwork: () -> Unit = {},
    keepScreenAwake: KeepScreenAwake = KeepScreenAwake.SYSTEM,
    onKeepScreenAwake: (KeepScreenAwake) -> Unit = {},
    onToolbar: () -> Unit = {},
    onControlItems: () -> Unit = {},
    onSshKeys: () -> Unit = {},
    keyboardSuggestionsEnabled: Boolean = false,
    onKeyboardSuggestions: (Boolean) -> Unit = {},
    language: String = "system",
    onLanguage: () -> Unit = {},
    terminalPadding: TerminalPadding = TerminalPadding.NORMAL,
    onTerminalPadding: (TerminalPadding) -> Unit = {},
    extendPadding: Boolean = true,
    onExtendPadding: (Boolean) -> Unit = {},
    predictiveEcho: PredictiveEcho = PredictiveEcho.SLOW,
    onPredictiveEcho: (PredictiveEcho) -> Unit = {},
    onServers: () -> Unit = {},
    serverCount: Int = 0,
    onPortForwards: () -> Unit = {},
    activeForwardCount: Int = 0,
    appearanceSummary: String = "",
    fontSummary: String = "",
    networkSummary: String = "",
    sshKeyCount: Int = 0,
    backgroundAlertsEnabled: Boolean = false,
    initialPage: PreferencesPage = PreferencesPage.ROOT,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
) {
    val frost = Modifier.drawerFrost(hazeState, BottomSheetDefaults.ExpandedShape)
    val gesture = remember { SheetGesture() }
    var isPullingHandle by remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(initialPage) }
    var search by rememberSaveable { mutableStateOf("") }

    DrawerSheet(onClose, dismissOnBack = page == PreferencesPage.ROOT) { dismiss ->
        BackHandler(enabled = page != PreferencesPage.ROOT) { page = PreferencesPage.ROOT }
        val pull by rememberUpdatedState(LocalDrawerPull.current)
        val scheme = MaterialTheme.colorScheme
        val languageSummary =
            when (language) {
                "zh" -> stringResource(R.string.language_zh)
                "en" -> stringResource(R.string.language_en)
                else -> stringResource(R.string.language_system)
            }
        val alertsStateLabel =
            stringResource(
                if (backgroundAlertsEnabled) R.string.settings_state_on
                else R.string.settings_state_off,
            )
        val pageTitle =
            when (page) {
                PreferencesPage.ROOT -> stringResource(R.string.preferences)
                PreferencesPage.GENERAL -> stringResource(R.string.settings_cat_general)
                PreferencesPage.TERMINAL -> stringResource(R.string.settings_cat_terminal)
                PreferencesPage.KEYBOARD -> stringResource(R.string.settings_cat_keyboard)
            }
        val backDesc = stringResource(R.string.settings_back_to_root)

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val contentMaxHeight = (maxHeight - 64.dp).coerceAtLeast(220.dp)
            Column(
                frost
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .imePadding()
                    .pointerInput(Unit) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down =
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                            val inHandle = down.position.y <= gesture.handleZoneBottomPx
                            val pointerId = down.id
                            val startX = down.position.x
                            val startY = down.position.y
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                    if (inHandle && change != null && change.pressed) {
                                        val dx = change.position.x - startX
                                        val dy = change.position.y - startY
                                        isPullingHandle = dy > touchSlop && dy > kotlin.math.abs(dx)
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                            } finally {
                                isPullingHandle = false
                            }
                        }
                    },
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .testTag("Preferences handle zone")
                        .onGloballyPositioned {
                            gesture.handleZoneBottomPx = it.size.height.toFloat()
                        },
                ) {
                    DrawerHandle(
                        dismiss,
                        active = isPullingHandle,
                        modifier = Modifier.testTag("Preferences drawer handle"),
                    )
                    Box(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { pull?.start?.invoke() },
                                    onDragEnd = { pull?.finish?.invoke(true) },
                                    onDragCancel = { pull?.finish?.invoke(false) },
                                    onVerticalDrag = { change, amount ->
                                        change.consume()
                                        pull?.move?.invoke(amount)
                                    },
                                )
                            },
                    ) {
                        if (page != PreferencesPage.ROOT) {
                            ChromeButton(
                                ChromeIcon.LEFT,
                                backDesc,
                                modifier = Modifier.align(Alignment.CenterStart),
                                onClick = { page = PreferencesPage.ROOT },
                            )
                        }
                        Text(
                            pageTitle,
                            modifier = Modifier.align(Alignment.Center),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ChromeButton(
                            ChromeIcon.CLOSE,
                            stringResource(R.string.close_preferences),
                            modifier = Modifier.align(Alignment.CenterEnd),
                            onClick = dismiss,
                        )
                    }
                }

                Box(Modifier.fillMaxWidth().testTag("Preferences body area")) {
                    val rootScroll = rememberScrollState()
                    val subScroll = rememberScrollState()
                    LaunchedEffect(page) { if (page != PreferencesPage.ROOT) subScroll.scrollTo(0) }
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(max = contentMaxHeight)
                            .verticalScroll(
                                if (page == PreferencesPage.ROOT) rootScroll else subScroll,
                            )
                            .padding(horizontal = 16.dp)
                            .padding(top = 6.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val trimmedQuery = search.trim().lowercase(Locale.ROOT)
                        if (page == PreferencesPage.ROOT && trimmedQuery.isNotEmpty()) {
                            SettingsSearchResults(
                                query = trimmedQuery,
                                languageSummary = languageSummary,
                                alertsStateLabel = alertsStateLabel,
                                appearanceSummary = appearanceSummary,
                                fontSummary = fontSummary,
                                networkSummary = networkSummary,
                                serverCount = serverCount,
                                sshKeyCount = sshKeyCount,
                                activeForwardCount = activeForwardCount,
                                immersiveStatusBar = immersiveStatusBar,
                                onImmersiveStatusBar = onImmersiveStatusBar,
                                extendPadding = extendPadding,
                                onExtendPadding = onExtendPadding,
                                floatingTabs = floatingTabs,
                                onFloatingTabs = onFloatingTabs,
                                minimizeFloatingPanes = minimizeFloatingPanes,
                                onMinimizeFloatingPanes = onMinimizeFloatingPanes,
                                frostedEffectsEnabled = frostedEffectsEnabled,
                                onFrostedEffects = onFrostedEffects,
                                codexTitleAttention = codexTitleAttention,
                                onCodexTitleAttention = onCodexTitleAttention,
                                toolbarWithKeyboardOnly = toolbarWithKeyboardOnly,
                                onToolbarWithKeyboardOnly = onToolbarWithKeyboardOnly,
                                toolbarSystemColors = toolbarSystemColors,
                                onToolbarSystemColors = onToolbarSystemColors,
                                enterSubmits = enterSubmits,
                                onEnterSubmits = onEnterSubmits,
                                separateSendAndNewline = separateSendAndNewline,
                                onSeparateSendAndNewline = onSeparateSendAndNewline,
                                hideKeyboardAfterSending = hideKeyboardAfterSending,
                                onHideKeyboardAfterSending = onHideKeyboardAfterSending,
                                keyboardSuggestionsEnabled = keyboardSuggestionsEnabled,
                                onKeyboardSuggestions = onKeyboardSuggestions,
                                arrowJoystickEnabled = arrowJoystickEnabled,
                                onArrowJoystick = onArrowJoystick,
                                onLanguage = onLanguage,
                                onAlerts = onAlerts,
                                onServers = onServers,
                                onAppearance = onAppearance,
                                onFont = onFont,
                                onNetwork = onNetwork,
                                onSshKeys = onSshKeys,
                                onPortForwards = onPortForwards,
                                onToolbar = onToolbar,
                                onControlItems = onControlItems,
                                onNeovim = onNeovim,
                                onAbout = onAbout,
                                onOpenPage = { next ->
                                    search = ""
                                    page = next
                                },
                            )
                        } else {
                            when (page) {
                                PreferencesPage.ROOT -> {
                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.settings_cat_general),
                                            icon = ChromeIcon.SETTINGS,
                                            detail = languageSummary,
                                            onClick = { page = PreferencesPage.GENERAL },
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.settings_cat_hosts),
                                            icon = ChromeIcon.SERVER,
                                            count = serverCount,
                                            onClick = onServers,
                                        )
                                    }

                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.appearance),
                                            icon = ChromeIcon.SUN,
                                            detail = appearanceSummary.ifBlank { null },
                                            onClick = onAppearance,
                                        )
                                    }

                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.settings_cat_terminal),
                                            icon = ChromeIcon.SESSIONS,
                                            detail = fontSummary.ifBlank { null },
                                            onClick = { page = PreferencesPage.TERMINAL },
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.settings_cat_keyboard),
                                            icon = ChromeIcon.KEYBOARD,
                                            onClick = { page = PreferencesPage.KEYBOARD },
                                        )
                                    }

                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.network),
                                            icon = ChromeIcon.SERVER,
                                            detail = networkSummary.ifBlank { null },
                                            onClick = onNetwork,
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.ssh_keys),
                                            icon = ChromeIcon.COPY,
                                            count = sshKeyCount.takeIf { it > 0 },
                                            onClick = onSshKeys,
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.port_forwarding),
                                            icon = ChromeIcon.PORT_FORWARD,
                                            count = activeForwardCount.takeIf { it > 0 },
                                            onClick = onPortForwards,
                                        )
                                    }

                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.about_rexling),
                                            icon = ChromeIcon.MORE,
                                            detail = BuildConfig.VERSION_NAME,
                                            onClick = onAbout,
                                        )
                                    }
                                }

                                PreferencesPage.GENERAL -> {
                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.language),
                                            icon = ChromeIcon.SETTINGS,
                                            detail = languageSummary,
                                            onClick = onLanguage,
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.background_alerts),
                                            icon = ChromeIcon.EYE,
                                            detail = alertsStateLabel,
                                            onClick = onAlerts,
                                        )
                                    }

                                    PreferencesGroupCard(
                                        title = stringResource(R.string.keep_screen_awake),
                                    ) {
                                        KeepScreenAwake.entries.forEachIndexed { index, mode ->
                                            if (index > 0) CategoryDivider(withIcon = false)
                                            CleanRadioRow(
                                                label = stringResource(mode.labelRes),
                                                selected = mode == keepScreenAwake,
                                                onClick = { onKeepScreenAwake(mode) },
                                            )
                                        }
                                    }

                                    PreferencesGroupCard(
                                        title = stringResource(R.string.port_conflict_title),
                                    ) {
                                        PortConflictPolicy.entries.forEachIndexed { index, choice ->
                                            if (index > 0) CategoryDivider(withIcon = false)
                                            CleanRadioRow(
                                                label = stringResource(choice.labelRes),
                                                selected = PortForwards.policy == choice,
                                                onClick = { PortForwards.changePolicy(choice) },
                                            )
                                        }
                                    }
                                }

                                PreferencesPage.TERMINAL -> {
                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.font_size),
                                            icon = ChromeIcon.EDIT,
                                            detail = fontSummary.ifBlank { null },
                                            onClick = onFont,
                                        )
                                        CategoryDivider(withIcon = false)
                                        SegmentedSettingRow(
                                            title = stringResource(R.string.terminal_padding),
                                            options = TerminalPadding.entries,
                                            selected = terminalPadding,
                                            label = { option ->
                                                stringResource(
                                                    when (option) {
                                                        TerminalPadding.NONE ->
                                                            R.string.terminal_padding_none
                                                        TerminalPadding.SMALL ->
                                                            R.string.terminal_padding_small
                                                        TerminalPadding.NORMAL ->
                                                            R.string.terminal_padding_normal
                                                    },
                                                )
                                            },
                                            onSelect = onTerminalPadding,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.extend_padding),
                                            checked = extendPadding,
                                            onChange = onExtendPadding,
                                        )
                                    }

                                    PreferencesGroupCard {
                                        SegmentedSettingRow(
                                            title = stringResource(R.string.compact_header_mode),
                                            options = CompactHeaderMode.entries,
                                            selected = compactHeaderMode,
                                            label = { stringResource(it.labelRes) },
                                            onSelect = onCompactHeaderMode,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.immersive_mode),
                                            checked = immersiveStatusBar,
                                            onChange = onImmersiveStatusBar,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.frosted_effects),
                                            checked = frostedEffectsEnabled,
                                            onChange = onFrostedEffects,
                                        )
                                    }

                                    TabLayoutPreferences(
                                        layouts = tabLayouts,
                                        window = tabWidth,
                                        onChange = onTabLayout,
                                        floatingTabs = floatingTabs,
                                        onFloatingTabs = onFloatingTabs,
                                    )

                                    PaneLayoutPreferences(
                                        layouts = paneLayouts,
                                        current = paneOrientation,
                                        onChange = onPaneLayout,
                                        minimizeFloatingPanes = minimizeFloatingPanes,
                                        onMinimizeFloatingPanes = onMinimizeFloatingPanes,
                                    )

                                    PreferencesGroupCard(
                                        title = stringResource(R.string.section_experimental),
                                    ) {
                                        SegmentedSettingRow(
                                            title = stringResource(R.string.predictive_echo),
                                            options = PredictiveEcho.entries,
                                            selected = predictiveEcho,
                                            label = { stringResource(it.labelRes) },
                                            onSelect = onPredictiveEcho,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.codex_title_attention),
                                            checked = codexTitleAttention,
                                            onChange = onCodexTitleAttention,
                                        )
                                    }
                                }

                                PreferencesPage.KEYBOARD -> {
                                    PreferencesGroupCard {
                                        CategoryRow(
                                            label = stringResource(R.string.keyboard_toolbar),
                                            icon = ChromeIcon.KEYBOARD,
                                            onClick = onToolbar,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label =
                                                stringResource(
                                                    R.string.show_toolbar_only_with_keyboard,
                                                ),
                                            checked = toolbarWithKeyboardOnly,
                                            onChange = onToolbarWithKeyboardOnly,
                                        )
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            CategoryDivider(withIcon = false)
                                            CleanSwitchRow(
                                                label =
                                                    stringResource(R.string.toolbar_system_colors),
                                                checked = toolbarSystemColors,
                                                onChange = onToolbarSystemColors,
                                            )
                                        }
                                    }

                                    PreferencesGroupCard {
                                        CleanSwitchRow(
                                            label = stringResource(R.string.keyboard_enter_sends),
                                            checked = enterSubmits,
                                            onChange = onEnterSubmits,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.adaptive_toolbar_enter),
                                            checked = separateSendAndNewline,
                                            onChange = onSeparateSendAndNewline,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label =
                                                stringResource(
                                                    R.string.hide_keyboard_after_sending,
                                                ),
                                            checked = hideKeyboardAfterSending,
                                            onChange = onHideKeyboardAfterSending,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.keyboard_suggestions),
                                            checked = keyboardSuggestionsEnabled,
                                            onChange = onKeyboardSuggestions,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CleanSwitchRow(
                                            label = stringResource(R.string.use_joystick),
                                            checked = arrowJoystickEnabled,
                                            onChange = onArrowJoystick,
                                        )
                                    }

                                    PreferencesGroupCard {
                                        SegmentedSettingRow(
                                            title = stringResource(R.string.ctrl_shortcuts),
                                            options = ControlShortcutGesture.entries,
                                            selected = shortcutGesture,
                                            label = {
                                                if (it == ControlShortcutGesture.HOLD)
                                                    stringResource(R.string.ctrl_gesture_hold)
                                                else
                                                    stringResource(R.string.ctrl_gesture_double_tap)
                                            },
                                            onSelect = onShortcutGesture,
                                        )
                                        CategoryDivider(withIcon = false)
                                        CategoryRow(
                                            label = stringResource(R.string.ctrl_shortcut_buttons),
                                            icon = ChromeIcon.CONTROL,
                                            onClick = onControlItems,
                                        )
                                        CategoryDivider()
                                        CategoryRow(
                                            label = stringResource(R.string.neovim_shortcuts),
                                            icon = ChromeIcon.ESCAPE,
                                            onClick = onNeovim,
                                        )
                                    }
                                }
                            }
                        }

                        if (page == PreferencesPage.ROOT) {
                            Spacer(Modifier.height(2.dp))
                            SettingsSearchField(
                                query = search,
                                onQueryChange = { search = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val clearLabel = stringResource(R.string.home_clear_search)
    Row(
        Modifier.fillMaxWidth()
            .height(48.dp)
            .clip(RexTokens.shape.pill)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outlineVariant, RexTokens.shape.pill)
            .padding(horizontal = 14.dp)
            .testTag("Preferences search field"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChromeSymbol(ChromeIcon.SEARCH, Modifier.size(18.dp), scheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    stringResource(R.string.settings_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(32.dp).semantics { contentDescription = clearLabel },
            ) {
                ChromeSymbol(ChromeIcon.CLOSE, Modifier.size(16.dp), scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsSearchResults(
    query: String,
    languageSummary: String,
    alertsStateLabel: String,
    appearanceSummary: String,
    fontSummary: String,
    networkSummary: String,
    serverCount: Int,
    sshKeyCount: Int,
    activeForwardCount: Int,
    immersiveStatusBar: Boolean,
    onImmersiveStatusBar: (Boolean) -> Unit,
    extendPadding: Boolean,
    onExtendPadding: (Boolean) -> Unit,
    floatingTabs: Boolean,
    onFloatingTabs: (Boolean) -> Unit,
    minimizeFloatingPanes: Boolean,
    onMinimizeFloatingPanes: (Boolean) -> Unit,
    frostedEffectsEnabled: Boolean,
    onFrostedEffects: (Boolean) -> Unit,
    codexTitleAttention: Boolean,
    onCodexTitleAttention: (Boolean) -> Unit,
    toolbarWithKeyboardOnly: Boolean,
    onToolbarWithKeyboardOnly: (Boolean) -> Unit,
    toolbarSystemColors: Boolean,
    onToolbarSystemColors: (Boolean) -> Unit,
    enterSubmits: Boolean,
    onEnterSubmits: (Boolean) -> Unit,
    separateSendAndNewline: Boolean,
    onSeparateSendAndNewline: (Boolean) -> Unit,
    hideKeyboardAfterSending: Boolean,
    onHideKeyboardAfterSending: (Boolean) -> Unit,
    keyboardSuggestionsEnabled: Boolean,
    onKeyboardSuggestions: (Boolean) -> Unit,
    arrowJoystickEnabled: Boolean,
    onArrowJoystick: (Boolean) -> Unit,
    onLanguage: () -> Unit,
    onAlerts: () -> Unit,
    onServers: () -> Unit,
    onAppearance: () -> Unit,
    onFont: () -> Unit,
    onNetwork: () -> Unit,
    onSshKeys: () -> Unit,
    onPortForwards: () -> Unit,
    onToolbar: () -> Unit,
    onControlItems: () -> Unit,
    onNeovim: () -> Unit,
    onAbout: () -> Unit,
    onOpenPage: (PreferencesPage) -> Unit,
) {
    val languageLabel = stringResource(R.string.language)
    val alertsLabel = stringResource(R.string.background_alerts)
    val awakeLabel = stringResource(R.string.keep_screen_awake)
    val hostsLabel = stringResource(R.string.settings_cat_hosts)
    val appearanceLabel = stringResource(R.string.appearance)
    val fontLabel = stringResource(R.string.font_size)
    val paddingLabel = stringResource(R.string.terminal_padding)
    val extendPaddingLabel = stringResource(R.string.extend_padding)
    val compactHeaderLabel = stringResource(R.string.compact_header_mode)
    val immersiveLabel = stringResource(R.string.immersive_mode)
    val frostedLabel = stringResource(R.string.frosted_effects)
    val floatingTabLabel = stringResource(R.string.tab_floating)
    val minimizeFloatingLabel = stringResource(R.string.minimize_floating_panes)
    val echoLabel = stringResource(R.string.predictive_echo)
    val codexLabel = stringResource(R.string.codex_title_attention)
    val networkLabel = stringResource(R.string.network)
    val sshLabel = stringResource(R.string.ssh_keys)
    val forwardsLabel = stringResource(R.string.port_forwarding)
    val toolbarLabel = stringResource(R.string.keyboard_toolbar)
    val autoHideToolbarLabel = stringResource(R.string.show_toolbar_only_with_keyboard)
    val toolbarColorsLabel = stringResource(R.string.toolbar_system_colors)
    val enterLabel = stringResource(R.string.keyboard_enter_sends)
    val adaptiveEnterLabel = stringResource(R.string.adaptive_toolbar_enter)
    val hideKeyboardLabel = stringResource(R.string.hide_keyboard_after_sending)
    val suggestionsLabel = stringResource(R.string.keyboard_suggestions)
    val joystickLabel = stringResource(R.string.use_joystick)
    val ctrlButtonsLabel = stringResource(R.string.ctrl_shortcut_buttons)
    val neovimLabel = stringResource(R.string.neovim_shortcuts)
    val aboutLabel = stringResource(R.string.about_rexling)

    val catalog = buildList {
        add(
            SearchableSettingEntry("$languageLabel language locale 语言 中文 english") {
                CategoryRow(
                    languageLabel,
                    ChromeIcon.SETTINGS,
                    detail = languageSummary,
                    onClick = onLanguage,
                )
            },
        )
        add(
            SearchableSettingEntry("$alertsLabel alerts notifications 提醒 通知 后台") {
                CategoryRow(
                    alertsLabel,
                    ChromeIcon.EYE,
                    detail = alertsStateLabel,
                    onClick = onAlerts,
                )
            },
        )
        add(
            SearchableSettingEntry("$awakeLabel screen awake 常亮 屏幕") {
                CategoryRow(
                    awakeLabel,
                    ChromeIcon.SUN,
                    onClick = { onOpenPage(PreferencesPage.GENERAL) },
                )
            },
        )
        add(
            SearchableSettingEntry("$hostsLabel servers hosts 主机 服务器 qr") {
                CategoryRow(hostsLabel, ChromeIcon.SERVER, count = serverCount, onClick = onServers)
            },
        )
        add(
            SearchableSettingEntry("$appearanceLabel theme dark light 外观 主题 深色 浅色 配色") {
                CategoryRow(
                    appearanceLabel,
                    ChromeIcon.SUN,
                    detail = appearanceSummary.ifBlank { null },
                    onClick = onAppearance,
                )
            },
        )
        add(
            SearchableSettingEntry("$fontLabel font text size 字号 字体") {
                CategoryRow(
                    fontLabel,
                    ChromeIcon.EDIT,
                    detail = fontSummary.ifBlank { null },
                    onClick = onFont,
                )
            },
        )
        add(
            SearchableSettingEntry("$paddingLabel padding margin 边距 内边距") {
                CategoryRow(
                    paddingLabel,
                    ChromeIcon.SESSIONS,
                    onClick = { onOpenPage(PreferencesPage.TERMINAL) },
                )
            },
        )
        add(
            SearchableSettingEntry("$extendPaddingLabel extend padding 延伸 边缘") {
                CleanSwitchRow(extendPaddingLabel, extendPadding, onExtendPadding)
            },
        )
        add(
            SearchableSettingEntry("$compactHeaderLabel header compact 紧凑 顶栏 标题栏") {
                CategoryRow(
                    compactHeaderLabel,
                    ChromeIcon.SESSIONS,
                    onClick = { onOpenPage(PreferencesPage.TERMINAL) },
                )
            },
        )
        add(
            SearchableSettingEntry("$immersiveLabel immersive status bar 沉浸 状态栏") {
                CleanSwitchRow(immersiveLabel, immersiveStatusBar, onImmersiveStatusBar)
            },
        )
        add(
            SearchableSettingEntry("$frostedLabel frosted blur glass 磨砂 毛玻璃 模糊") {
                CleanSwitchRow(frostedLabel, frostedEffectsEnabled, onFrostedEffects)
            },
        )
        add(
            SearchableSettingEntry("$floatingTabLabel floating tabs rail 悬浮 标签栏") {
                CleanSwitchRow(floatingTabLabel, floatingTabs, onFloatingTabs)
            },
        )
        add(
            SearchableSettingEntry("$minimizeFloatingLabel floating panes dock 浮动 窗格 最小化") {
                CleanSwitchRow(
                    minimizeFloatingLabel,
                    minimizeFloatingPanes,
                    onMinimizeFloatingPanes,
                )
            },
        )
        add(
            SearchableSettingEntry("$echoLabel predictive echo latency 预测 回显 延迟") {
                CategoryRow(
                    echoLabel,
                    ChromeIcon.SESSIONS,
                    onClick = { onOpenPage(PreferencesPage.TERMINAL) },
                )
            },
        )
        add(
            SearchableSettingEntry("$codexLabel codex attention 实验") {
                CleanSwitchRow(codexLabel, codexTitleAttention, onCodexTitleAttention)
            },
        )
        add(
            SearchableSettingEntry("$networkLabel tailscale vpn headscale 网络 路由") {
                CategoryRow(
                    networkLabel,
                    ChromeIcon.SERVER,
                    detail = networkSummary.ifBlank { null },
                    onClick = onNetwork,
                )
            },
        )
        add(
            SearchableSettingEntry("$sshLabel ssh key 私钥 密钥") {
                CategoryRow(
                    sshLabel,
                    ChromeIcon.COPY,
                    count = sshKeyCount.takeIf { it > 0 },
                    onClick = onSshKeys,
                )
            },
        )
        add(
            SearchableSettingEntry("$forwardsLabel port forward 端口 转发") {
                CategoryRow(
                    forwardsLabel,
                    ChromeIcon.PORT_FORWARD,
                    count = activeForwardCount.takeIf { it > 0 },
                    onClick = onPortForwards,
                )
            },
        )
        add(
            SearchableSettingEntry("$toolbarLabel keyboard toolbar 键盘 工具栏 按键") {
                CategoryRow(toolbarLabel, ChromeIcon.KEYBOARD, onClick = onToolbar)
            },
        )
        add(
            SearchableSettingEntry("$autoHideToolbarLabel auto hide toolbar 自动隐藏 工具栏") {
                CleanSwitchRow(
                    autoHideToolbarLabel,
                    toolbarWithKeyboardOnly,
                    onToolbarWithKeyboardOnly,
                )
            },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(
                SearchableSettingEntry("$toolbarColorsLabel toolbar system colors 系统配色") {
                    CleanSwitchRow(toolbarColorsLabel, toolbarSystemColors, onToolbarSystemColors)
                },
            )
        }
        add(
            SearchableSettingEntry("$enterLabel enter submit send 回车 发送") {
                CleanSwitchRow(enterLabel, enterSubmits, onEnterSubmits)
            },
        )
        add(
            SearchableSettingEntry(
                "$adaptiveEnterLabel adaptive enter newline send claude codex opencode pi 自适应 换行 发送",
            ) {
                CleanSwitchRow(
                    adaptiveEnterLabel,
                    separateSendAndNewline,
                    onSeparateSendAndNewline,
                )
            },
        )
        add(
            SearchableSettingEntry(
                "$hideKeyboardLabel hide dismiss keyboard after sending 发送 收起 隐藏 键盘",
            ) {
                CleanSwitchRow(
                    hideKeyboardLabel,
                    hideKeyboardAfterSending,
                    onHideKeyboardAfterSending,
                )
            },
        )
        add(
            SearchableSettingEntry("$suggestionsLabel gboard suggestions 候选词 纠错 联想") {
                CleanSwitchRow(suggestionsLabel, keyboardSuggestionsEnabled, onKeyboardSuggestions)
            },
        )
        add(
            SearchableSettingEntry("$joystickLabel arrow joystick 方向键 摇杆") {
                CleanSwitchRow(joystickLabel, arrowJoystickEnabled, onArrowJoystick)
            },
        )
        add(
            SearchableSettingEntry("$ctrlButtonsLabel ctrl control shortcuts 快捷键 组合键") {
                CategoryRow(ctrlButtonsLabel, ChromeIcon.CONTROL, onClick = onControlItems)
            },
        )
        add(
            SearchableSettingEntry("$neovimLabel neovim vim wheel 转盘 快捷菜单") {
                CategoryRow(neovimLabel, ChromeIcon.ESCAPE, onClick = onNeovim)
            },
        )
        add(
            SearchableSettingEntry("$aboutLabel about version build 关于 版本") {
                CategoryRow(
                    aboutLabel,
                    ChromeIcon.MORE,
                    detail = BuildConfig.VERSION_NAME,
                    onClick = onAbout,
                )
            },
        )
    }

    val matches = catalog.filter { it.keywords.lowercase(Locale.ROOT).contains(query) }
    if (matches.isEmpty()) {
        Text(
            stringResource(R.string.settings_no_matches),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 20.dp),
        )
    } else {
        PreferencesGroupCard {
            matches.forEachIndexed { index, item ->
                if (index > 0) CategoryDivider(withIcon = false)
                item.render()
            }
        }
    }
}

@Composable
private fun PreferencesGroupCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 14.dp, top = 2.dp),
            )
        }
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface,
            border = BorderStroke(0.5.dp, scheme.outlineVariant),
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun CategoryDivider(withIcon: Boolean = true) {
    Box(
        Modifier.padding(start = if (withIcon) 52.dp else 16.dp)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun CategoryRow(
    label: String,
    icon: ChromeIcon,
    detail: String? = null,
    count: Int? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChromeSymbol(icon, Modifier.size(20.dp), scheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Box(
                Modifier.clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
        } else if (detail != null) {
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 156.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        ChromeSymbol(ChromeIcon.RIGHT, Modifier.size(16.dp), scheme.onSurfaceVariant)
    }
}

@Composable
private fun CleanSwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 54.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun CleanRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            ChromeSymbol(ChromeIcon.CHECK, Modifier.size(18.dp), scheme.primary)
        }
    }
}

@Composable
private fun <T> SegmentedSettingRow(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        PreferenceSegments(
            options = options,
            selected = selected,
            label = label,
            showCheck = true,
            onSelect = onSelect,
        )
    }
}

@Composable
internal fun LanguageSheet(
    language: String,
    onLanguage: (String) -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    onClose: () -> Unit,
) {
    SettingsDrawer(
        stringResource(R.string.language),
        stringResource(R.string.close_language),
        onClose,
        hazeState,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PreferencesGroupCard {
                val options =
                    listOf(
                        "system" to R.string.language_system,
                        "zh" to R.string.language_zh,
                        "en" to R.string.language_en,
                    )
                options.forEachIndexed { index, (key, labelRes) ->
                    if (index > 0) CategoryDivider(withIcon = false)
                    CleanRadioRow(
                        label = stringResource(labelRes),
                        selected = language == key,
                        onClick = { onLanguage(key) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun LanguageDialog(
    language: String,
    onLanguage: (String) -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    onClose: () -> Unit,
) = LanguageSheet(language, onLanguage, hazeState, onClose)

@Composable
private fun TabLayoutPreferences(
    layouts: Map<TabWidthClass, TabBarLayout>,
    window: Pair<TabWidthClass, Int>,
    onChange: (TabWidthClass, TabBarLayout) -> Unit,
    floatingTabs: Boolean,
    onFloatingTabs: (Boolean) -> Unit,
) {
    val (current, widthDp) = window
    var editing by rememberSaveable(current) { mutableStateOf<TabWidthClass?>(current) }
    PreferenceProfiles(
        stringResource(R.string.tabs_by_window_width),
        Modifier.testTag("Tab width profiles"),
    ) {
        TabWidthClass.entries.forEachIndexed { index, profile ->
            if (index > 0) ProfileDivider()
            TabLayoutProfile(
                profile,
                layouts[profile] ?: TabBarLayout(),
                profile == current,
                widthDp,
                profile == editing,
                onToggle = { editing = if (editing == profile) null else profile },
                onChange = { onChange(profile, it) },
            )
        }
        ProfileDivider()
        CleanSwitchRow(
            label = stringResource(R.string.tab_floating),
            checked = floatingTabs,
            onChange = onFloatingTabs,
        )
    }
}

@Composable
private fun PaneLayoutPreferences(
    layouts: Map<PaneOrientation, Boolean>,
    current: PaneOrientation,
    onChange: (PaneOrientation, Boolean) -> Unit,
    minimizeFloatingPanes: Boolean,
    onMinimizeFloatingPanes: (Boolean) -> Unit,
) {
    var editing by rememberSaveable(current) { mutableStateOf<PaneOrientation?>(current) }
    PreferenceProfiles(stringResource(R.string.panes_by_orientation)) {
        PaneOrientation.entries.forEachIndexed { index, orientation ->
            if (index > 0) ProfileDivider()
            val multiple = layouts[orientation] == true
            val expanded = orientation == editing
            PreferenceProfile(
                stringResource(orientation.titleRes),
                paneLayoutLabel(multiple),
                orientation == current,
                expanded,
                onToggle = { editing = if (expanded) null else orientation },
                icon = { PaneOrientationGlyph(orientation, expanded) },
            ) {
                PreferenceSegments(
                    listOf(false, true),
                    multiple,
                    { paneLayoutLabel(it) },
                    showCheck = true,
                    onSelect = { onChange(orientation, it) },
                )
            }
        }
        ProfileDivider()
        CleanSwitchRow(
            label = stringResource(R.string.minimize_floating_panes),
            checked = minimizeFloatingPanes,
            onChange = onMinimizeFloatingPanes,
        )
    }
}

@Composable
private fun paneLayoutLabel(multiple: Boolean) =
    stringResource(if (multiple) R.string.multiple_panes else R.string.single_pane)

@Composable
private fun PreferenceProfiles(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 14.dp, top = 2.dp),
        )
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(0.5.dp, colors.outlineVariant),
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun ProfileDivider() {
    Box(
        Modifier.fillMaxWidth().height(0.5.dp).background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun TabLayoutProfile(
    profile: TabWidthClass,
    layout: TabBarLayout,
    current: Boolean,
    widthDp: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onChange: (TabBarLayout) -> Unit,
) {
    val summary =
        if (layout.side)
            stringResource(
                R.string.tab_summary_side_format,
                stringResource(layout.position.labelRes),
                stringResource(layout.style.labelRes).lowercase(),
            )
        else stringResource(R.string.tab_summary_bottom)
    PreferenceProfile(
        stringResource(profile.titleRes),
        summary,
        current,
        expanded,
        onToggle,
        icon = { TabWidthGlyph(profile, expanded) },
    ) {
        val range = stringResource(profile.rangeRes)
        Text(stringResource(R.string.position_label), style = SettingsType.paneTitle)
        PreferenceSegments(
            TabBarPosition.entries,
            layout.position,
            { stringResource(it.labelRes) },
        ) {
            onChange(layout.copy(position = it))
        }
        if (layout.side) {
            Spacer(Modifier.height(2.dp))
            Text(stringResource(R.string.sidebar_style), style = SettingsType.paneTitle)
            PreferenceSegments(
                TabRailStyle.entries,
                layout.style,
                { stringResource(it.labelRes) },
            ) {
                onChange(layout.copy(style = it))
            }
        }
        Text(
            if (current && widthDp > 0)
                stringResource(R.string.tab_width_current_range_format, range, widthDp)
            else range,
            style = SettingsType.paneDetail,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PreferenceProfile(
    title: String,
    summary: String,
    current: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val stateLabel =
        stringResource(
            if (expanded) R.string.a11y_state_expanded else R.string.a11y_state_collapsed,
        )
    Column(
        Modifier.fillMaxWidth()
            .background(
                if (expanded) tintOver(colors.primary, colors.surface, 0.04f)
                else Color.Transparent,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = stateLabel }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(title, style = SettingsType.paneTitle)
                    if (current)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        ) {
                            Text(
                                stringResource(R.string.tab_width_now),
                                Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = SettingsType.paneDetail,
                            )
                        }
                }
                if (!expanded)
                    Text(summary, style = SettingsType.paneDetail, color = colors.onSurfaceVariant)
            }
            ChromeSymbol(
                ChromeIcon.CHEVRON,
                Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
                colors.onSurfaceVariant,
            )
        }
        if (expanded)
            Column(
                Modifier.fillMaxWidth().padding(start = 66.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content,
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> PreferenceSegments(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    showCheck: Boolean = false,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            val active = option == selected
            SegmentedButton(
                selected = active,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = { if (showCheck) SegmentedButtonDefaults.Icon(active) },
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.primaryContainer,
                        activeContentColor = colors.onPrimaryContainer,
                    ),
            ) {
                Text(
                    label(option),
                    style = SettingsType.paneDetail,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TabWidthGlyph(width: TabWidthClass, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    val strokeColor = if (active) colors.primary else colors.onSurfaceVariant
    Canvas(Modifier.size(40.dp, 32.dp)) {
        val deviceWidth =
            when (width) {
                TabWidthClass.NARROW -> 12.dp
                TabWidthClass.MEDIUM -> 20.dp
                TabWidthClass.WIDE -> 34.dp
            }.toPx()
        val height = 26.dp.toPx()
        val corner = CornerRadius(3.5.dp.toPx())
        val stroke = 1.5.dp.toPx()
        val origin = Offset((size.width - deviceWidth) / 2, (size.height - height) / 2)
        val device = Size(deviceWidth, height)
        if (active) drawRoundRect(colors.primaryContainer, origin, device, corner)
        drawRoundRect(strokeColor, origin, device, corner, style = Stroke(stroke))
        if (width != TabWidthClass.NARROW) {
            val hinge = if (width == TabWidthClass.WIDE) center.x else origin.x + 4.dp.toPx()
            val inset = if (width == TabWidthClass.WIDE) 0.dp else 3.dp
            drawLine(
                strokeColor,
                Offset(hinge, origin.y + inset.toPx()),
                Offset(hinge, origin.y + height - inset.toPx()),
                stroke,
            )
        }
    }
}

@Composable
private fun PaneOrientationGlyph(orientation: PaneOrientation, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.size(40.dp, 32.dp)) {
        val portrait = orientation == PaneOrientation.PORTRAIT
        val device =
            if (portrait) Size(18.dp.toPx(), 28.dp.toPx()) else Size(28.dp.toPx(), 18.dp.toPx())
        val origin = Offset((size.width - device.width) / 2, (size.height - device.height) / 2)
        val corner = CornerRadius(3.5.dp.toPx())
        if (active) drawRoundRect(colors.primaryContainer, origin, device, corner)
        drawRoundRect(
            if (active) colors.primary else colors.onSurfaceVariant,
            origin,
            device,
            corner,
            style = Stroke(1.5.dp.toPx()),
        )
    }
}

/** Pointer bookkeeping for the sheet: read from gesture callbacks, never from composition. */
private class SheetGesture {
    var handleZoneBottomPx = 0f
}
