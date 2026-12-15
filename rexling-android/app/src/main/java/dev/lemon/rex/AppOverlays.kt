package dev.lemon.rex

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import java.util.Locale

internal class AppOverlayController {
    val settings = mutableStateListOf<SettingsRoute>()
    var serversOpen by mutableStateOf(false)
    var editorOpen by mutableStateOf(false)
    var editingServer by mutableStateOf<ServerProfile?>(null)
    var scanningQr by mutableStateOf(false)
    var forwardsOpen by mutableStateOf(false)
    var forwardsServerId by mutableStateOf<String?>(null)
    var networkOverrideServer by mutableStateOf<ServerProfile?>(null)
    var newSessionServer by mutableStateOf<ServerProfile?>(null)
    var renameSessionTarget by mutableStateOf<SessionTarget?>(null)
    var closeSessionTarget by mutableStateOf<SessionTarget?>(null)

    val anyModalOpen: Boolean
        get() =
            settings.isNotEmpty() ||
                serversOpen ||
                editorOpen ||
                scanningQr ||
                forwardsOpen ||
                networkOverrideServer != null ||
                newSessionServer != null ||
                renameSessionTarget != null ||
                closeSessionTarget != null

    fun openSettings(route: SettingsRoute) {
        SettingsNav.open(settings, route)
    }

    fun closeSettings(index: Int, route: SettingsRoute) {
        SettingsNav.close(settings, index, route)
    }

    fun openAddServer() {
        editingServer = null
        editorOpen = true
    }

    fun openEditServer(server: ServerProfile) {
        editingServer = server
        editorOpen = true
    }

    fun openForwards(serverId: String? = null) {
        forwardsServerId = serverId
        forwardsOpen = true
    }

    fun openNetwork(server: ServerProfile) {
        networkOverrideServer = server
    }
}

@Composable
internal fun AppSharedOverlays(
    model: RexModel,
    overlays: AppOverlayController,
    hazeState: HazeState,
    requestLocalNetwork: LocalNetworkRequest = { _, denied -> denied() },
    withUploadNetwork: (() -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val tabWidth = currentTabWidth()
    val paneOrientation = currentPaneOrientation()
    val dark = LocalTerminalPalette.current.dark
    val sshKeys by NetworkSettings.sshKeys.collectAsStateWithLifecycle()
    val networkStatus by NetworkSettings.status.collectAsStateWithLifecycle()

    val appearanceModeLabel =
        stringResource(
            when (model.appearance) {
                Appearance.SYSTEM -> R.string.appearance_system
                Appearance.LIGHT -> R.string.appearance_light
                Appearance.DARK -> R.string.appearance_dark
            },
        )
    val activeThemeName = model.theme(dark).name
    val appearanceSummary = "$appearanceModeLabel · $activeThemeName"
    val currentFontSp = model.fontSizes.getValue(tabWidth.first)
    val fontSummary =
        stringResource(
            R.string.font_size_sp_format,
            String.format(Locale.ROOT, "%.1f", currentFontSp).removeSuffix(".0"),
        )
    val tailscaleBackend =
        networkStatus.optJSONObject("tailscale")?.optString("BackendState").orEmpty()
    val networkSummary =
        when {
            !NetworkSettings.tailscaleEnabled -> ""
            tailscaleBackend == "Running" -> "Tailscale"
            tailscaleBackend.isNotBlank() -> tailscaleBackend
            else -> ""
        }
    val activeForwardsCount = PortForwards.items.count { it.running }

    if (model.activityVisible) {
        ActivitySheet(
            model.activitySources,
            model::refreshActivity,
            model::openActivity,
            onClose = { model.showActivity(false) },
            onSeen = model::markActivitySeen,
            onMarkAll = model::markAllActivitySeen,
            hazeState = hazeState,
        )
    }

    NetworkPrompts()

    overlays.settings.forEachIndexed { index, route ->
        key(index, route) {
            val closeRoute = { overlays.closeSettings(index, route) }
            CompositionLocalProvider(LocalDrawerLayered provides (index > 0)) {
                when (route) {
                    SettingsRoute.Preferences ->
                        PreferencesSheet(
                            onAppearance = { overlays.openSettings(SettingsRoute.Appearance) },
                            onFont = { overlays.openSettings(SettingsRoute.FontSize) },
                            onAlerts = { overlays.openSettings(SettingsRoute.BackgroundAlerts) },
                            onAbout = { overlays.openSettings(SettingsRoute.About) },
                            onClose = closeRoute,
                            shortcutGesture = model.shortcutGesture,
                            onShortcutGesture = model::changeShortcutGesture,
                            onNeovim = { overlays.openSettings(SettingsRoute.Shortcuts) },
                            arrowJoystickEnabled = model.arrowJoystickEnabled,
                            onArrowJoystick = model::changeArrowJoystick,
                            enterSubmits = model.enterSubmits,
                            onEnterSubmits = model::changeEnterSubmits,
                            separateSendAndNewline = model.separateSendAndNewline,
                            onSeparateSendAndNewline = model::changeSeparateSendAndNewline,
                            hideKeyboardAfterSending = model.hideKeyboardAfterSending,
                            onHideKeyboardAfterSending = model::changeHideKeyboardAfterSending,
                            toolbarWithKeyboardOnly = model.toolbarWithKeyboardOnly,
                            onToolbarWithKeyboardOnly = model::changeToolbarWithKeyboardOnly,
                            toolbarSystemColors = model.toolbarSystemColors,
                            onToolbarSystemColors = model::changeToolbarSystemColors,
                            paneLayouts = model.paneLayouts,
                            paneOrientation = paneOrientation,
                            onPaneLayout = model::changePaneLayout,
                            tabLayouts = model.tabLayouts,
                            tabWidth = tabWidth,
                            onTabLayout = model::changeTabLayout,
                            floatingTabs = model.floatingTabs,
                            onFloatingTabs = model::changeFloatingTabs,
                            compactHeaderMode = model.compactHeaderMode,
                            onCompactHeaderMode = model::changeCompactHeaderMode,
                            immersiveStatusBar = model.immersiveStatusBar,
                            onImmersiveStatusBar = model::changeImmersiveStatusBar,
                            codexTitleAttention = model.experimentalCodexAttention,
                            onCodexTitleAttention = model::changeCodexAttention,
                            frostedEffectsEnabled = model.frostedEffectsEnabled,
                            onFrostedEffects = model::changeFrostedEffects,
                            minimizeFloatingPanes = model.minimizeFloatingPanes,
                            onMinimizeFloatingPanes = model::changeMinimizeFloatingPanes,
                            onNetwork = { overlays.openSettings(SettingsRoute.Network) },
                            keepScreenAwake = model.keepScreenAwake,
                            onKeepScreenAwake = model::changeKeepScreenAwake,
                            onToolbar = { overlays.openSettings(SettingsRoute.KeyboardToolbar) },
                            onControlItems = {
                                overlays.openSettings(SettingsRoute.ControlShortcuts)
                            },
                            onSshKeys = { overlays.openSettings(SettingsRoute.SshKeys) },
                            keyboardSuggestionsEnabled = model.keyboardSuggestions,
                            onKeyboardSuggestions = model::changeKeyboardSuggestions,
                            language = model.language,
                            onLanguage = { overlays.openSettings(SettingsRoute.Language) },
                            terminalPadding = model.terminalPadding,
                            onTerminalPadding = model::changeTerminalPadding,
                            extendPadding = model.extendPadding,
                            onExtendPadding = model::changeExtendPadding,
                            predictiveEcho = model.predictiveEcho,
                            onPredictiveEcho = model::changePredictiveEcho,
                            onServers = { overlays.serversOpen = true },
                            serverCount = model.servers.size,
                            onPortForwards = { overlays.openForwards(model.activeServerId) },
                            activeForwardCount = activeForwardsCount,
                            appearanceSummary = appearanceSummary,
                            fontSummary = fontSummary,
                            networkSummary = networkSummary,
                            sshKeyCount = sshKeys.size,
                            backgroundAlertsEnabled = model.backgroundAlerts,
                            hazeState = hazeState,
                        )
                    SettingsRoute.Appearance ->
                        AppearanceSheet(
                            model.appearance,
                            model.themes,
                            model.theme(false),
                            model.theme(true),
                            model::changeAppearance,
                            model::chooseTheme,
                            hazeState = hazeState,
                        ) {
                            closeRoute()
                        }
                    SettingsRoute.FontSize ->
                        FontSizeDialog(
                            model.fontSizes,
                            tabWidth.first,
                            model::changeFontSize,
                            hazeState = hazeState,
                        ) {
                            closeRoute()
                        }
                    SettingsRoute.Language ->
                        LanguageSheet(
                            model.language,
                            model::changeLanguage,
                            hazeState = hazeState,
                        ) {
                            closeRoute()
                        }
                    SettingsRoute.BackgroundAlerts ->
                        BackgroundAlertsDialog(model, hazeState = hazeState) { closeRoute() }
                    SettingsRoute.About -> AboutSheet(hazeState = hazeState) { closeRoute() }
                    SettingsRoute.KeyboardToolbar ->
                        KeyboardToolbarSheet(
                            model.toolbarKeys,
                            model::changeToolbar,
                            onClose = closeRoute,
                            hazeState = hazeState,
                        )
                    SettingsRoute.ControlShortcuts ->
                        ControlShortcutsSheet(
                            model.controlItems,
                            model::saveControlShortcuts,
                            onClose = closeRoute,
                            hazeState = hazeState,
                        )
                    SettingsRoute.SshKeys ->
                        SshKeysSheet(onClose = closeRoute, hazeState = hazeState)
                    SettingsRoute.Network -> {
                        val activeStatus =
                            model.serverStatuses[model.activeServerId]?.connected == true
                        NetworkSheet(
                            model.activeServer,
                            activeStatus,
                            hazeState = hazeState,
                            backgroundConnectionMinutes = model.backgroundConnectionMinutes,
                            onBackgroundConnectionMinutes =
                                model::changeBackgroundConnectionMinutes,
                        ) {
                            closeRoute()
                        }
                    }
                    SettingsRoute.Shortcuts ->
                        ShortcutProfilesSheet(
                            model.shortcutProfiles,
                            onEdit = { overlays.openSettings(SettingsRoute.ShortcutEditor(it)) },
                            onNew = { overlays.openSettings(SettingsRoute.ShortcutEditor("")) },
                            onEnabled = model::enableShortcutProfile,
                            onClose = closeRoute,
                            layout = model.neovimShortcutLayout,
                            onLayout = model::changeNeovimShortcutLayout,
                            effect = model.neovimShortcutEffect,
                            onEffect = model::changeNeovimShortcutEffect,
                            hapticsEnabled = model.neovimShortcutHaptics,
                            onHaptics = model::changeNeovimShortcutHaptics,
                            hazeState = hazeState,
                        )
                    is SettingsRoute.ShortcutEditor -> {
                        val id = route.id
                        val profile = model.shortcutProfiles.firstOrNull { it.id == id }
                        val saveId = remember(id) { profile?.id ?: ShortcutProfiles.newId() }
                        ShortcutProfileSheet(
                            profile,
                            onSave = { name, match, prefix, enter, text ->
                                model.saveShortcutProfile(
                                    saveId,
                                    name,
                                    match,
                                    prefix,
                                    enter,
                                    text,
                                )
                            },
                            onClose = closeRoute,
                            onDelete = profile?.let { { model.deleteShortcutProfile(it.id) } },
                            defaults =
                                when (id) {
                                    ShortcutProfiles.NEOVIM -> NeovimShortcuts.defaults
                                    ShortcutProfiles.SHELL -> ShortcutProfiles.shellDefaults
                                    else -> null
                                },
                            hazeState = hazeState,
                        )
                    }
                }
            }
        }
    }

    overlays.networkOverrideServer?.let { targetServer ->
        val connected = model.serverStatuses[targetServer.id]?.connected == true
        NetworkSheet(
            server = targetServer,
            serverConnected = connected,
            hazeState = hazeState,
            backgroundConnectionMinutes = model.backgroundConnectionMinutes,
            onBackgroundConnectionMinutes = model::changeBackgroundConnectionMinutes,
        ) {
            overlays.networkOverrideServer = null
        }
    }

    if (overlays.forwardsOpen) {
        val selectedForwardServer =
            overlays.forwardsServerId?.takeIf { it.isNotBlank() } ?: model.activeServerId
        PortForwardSheet(
            model.forwardServers(),
            selectedForwardServer,
            hazeState,
            onClose = {
                overlays.forwardsOpen = false
                overlays.forwardsServerId = null
            },
            onStart = { id ->
                val saved = PortForwards.items.firstOrNull { it.id == id }
                val target =
                    model.forwardServers().firstOrNull {
                        it.profile.id == saved?.serverId && it.profile.endpoint == saved.endpoint
                    }
                if (saved != null && target != null && target.session.isNotBlank())
                    PortForwards.update(
                        saved.copy(session = target.session, server = target.profile.label),
                    )
                withUploadNetwork { PortForwards.requestStart(context, id) }
            },
        ) { target, host, port, local ->
            withUploadNetwork {
                PortForwards.start(
                    context,
                    target.profile,
                    target.session,
                    host,
                    port,
                    local,
                )
            }
        }
    }

    if (overlays.serversOpen) {
        ServersSheet(model, requestLocalNetwork = requestLocalNetwork, hazeState = hazeState) {
            overlays.serversOpen = false
        }
    }

    if (overlays.editorOpen) {
        val target = overlays.editingServer
        ServerEditor(
            target,
            onClose = {
                overlays.editorOpen = false
                overlays.editingServer = null
            },
            status = model.serverStatuses[target?.id] ?: ServerStatus(),
            onRemove =
                target?.let { profile ->
                    {
                        model.forgetServer(profile.id)
                        overlays.editorOpen = false
                        overlays.editingServer = null
                    }
                },
            requestLocalNetwork = requestLocalNetwork,
            onSave = { label, url, icon -> model.saveServer(target?.id, label, url, icon) },
        )
    }

    if (overlays.scanningQr) {
        QrScannerDialog(
            onDismiss = { overlays.scanningQr = false },
            onScanned = { label, endpoint ->
                overlays.scanningQr = false
                model.saveServer(null, label, endpoint)
                model.connect(endpoint)
            },
        )
    }

    overlays.newSessionServer?.let { server ->
        val ready = model.serverStatuses[server.id]?.connected == true
        NewSessionDialog(
            serverLabel = server.label,
            enabled = ready,
            onCreate = { label -> model.createSessionFromHome(server.id, label) },
            onDismiss = { overlays.newSessionServer = null },
        )
    }

    overlays.renameSessionTarget?.let { target ->
        val enabled =
            model.serverStatuses[target.server.id]?.connected == true &&
                model.renamingSessionKey.isBlank()
        SessionRenameDialog(
            target = target,
            enabled = enabled,
            onSave = { newName ->
                if (model.renameSession(target, newName)) {
                    overlays.renameSessionTarget = null
                }
            },
            onDismiss = { overlays.renameSessionTarget = null },
        )
    }

    overlays.closeSessionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { overlays.closeSessionTarget = null },
            title = { Text(stringResource(R.string.close_session_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.close_session_confirm,
                        target.session.label,
                        target.server.label,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.closeSession(target)
                        overlays.closeSessionTarget = null
                    },
                ) {
                    Text(
                        stringResource(R.string.close_session),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { overlays.closeSessionTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
