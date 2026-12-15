package dev.lemon.rex

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

private val HOME_PAGE_PADDING = 16.dp
private val HOME_KEY_MARK = 16.dp
private val HOME_KEY_TEXT = 64.dp
private val HOME_MAX_WIDTH = 620.dp
private val HOME_RAIL_WIDTH = 80.dp

private val StringSetSaver: Saver<Set<String>, List<String>> =
    Saver(
        save = { it.toList() },
        restore = { it.toSet() },
    )

/** Preserves the project folder name at the tail of long working directory paths. */
internal fun compactHomePath(path: String, maxChars: Int = 28): String {
    val trimmed = path.trim()
    if (trimmed.length <= maxChars) return trimmed
    val parts = trimmed.split('/').filter { it.isNotEmpty() }
    if (parts.size <= 2) return "…" + trimmed.takeLast((maxChars - 1).coerceAtLeast(8))
    val prefix =
        when {
            trimmed.startsWith("~/") -> "~/"
            trimmed.startsWith("/") -> "/"
            else -> ""
        }
    val tail2 = "${parts[parts.lastIndex - 1]}/${parts.last()}"
    val candidate2 = "${prefix}…/$tail2"
    if (candidate2.length <= maxChars) return candidate2
    val tail1 = parts.last()
    val candidate1 = "${prefix}…/$tail1"
    return if (candidate1.length <= maxChars) candidate1
    else "${prefix}…" + tail1.takeLast((maxChars - prefix.length - 2).coerceAtLeast(6))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeScreen(
    hosts: List<HomeHostItem>,
    attentionCount: Int,
    networkAvailable: Boolean?,
    networkConfigError: String?,
    hazeState: HazeState,
    captureSheetBackdrop: Boolean,
    onConnectHost: (ServerProfile) -> Unit,
    onDisconnectHost: (ServerProfile) -> Unit,
    onRetryHost: (ServerProfile) -> Unit,
    onAddHost: () -> Unit,
    onScanQr: () -> Unit,
    onEditHost: (ServerProfile) -> Unit,
    onNewSession: (ServerProfile) -> Unit,
    onRenameSession: (SessionTarget) -> Unit,
    onCloseSession: (SessionTarget) -> Unit,
    onOpenSession: (ServerProfile, String) -> Unit,
    onOpenTab: (ServerProfile, String, HomeTabItem) -> Unit,
    onNewTab: (ServerProfile, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActivityDrawer: () -> Unit,
    onOpenNetwork: (ServerProfile) -> Unit,
    onOpenPortForwards: (ServerProfile) -> Unit,
    onStartShowcase: (() -> Unit)? = null,
) {
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var activeOnly by rememberSaveable { mutableStateOf(false) }
    var hostFilter by
        rememberSaveable(stateSaver = HostFilter.Saver) { mutableStateOf(HostFilter()) }
    var collapsedHosts by
        rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(emptySet()) }
    var collapsedSessions by
        rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(emptySet()) }
    var hostFilterSheetOpen by remember { mutableStateOf(false) }
    var actionHost by remember { mutableStateOf<HomeHostItem?>(null) }
    var actionSession by remember { mutableStateOf<Pair<HomeHostItem, HomeSessionItem>?>(null) }

    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch: () -> Unit = {
        searchOpen = false
        query = ""
        keyboard?.hide()
    }

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            searchFocus.requestFocus()
            keyboard?.show()
        }
    }
    BackHandler(enabled = searchOpen, onBack = closeSearch)
    BackHandler(enabled = !searchOpen && activeOnly) { activeOnly = false }

    val dockHaze = remember { HazeState() }
    val scheme = MaterialTheme.colorScheme
    val anyWorking = remember(hosts) { hosts.any { h -> h.sessions.any { it.hasWorking } } }
    val hasAnyActivity =
        remember(hosts, attentionCount) { attentionCount > 0 || hosts.any { it.hasLiveActivity } }
    val marquee = rememberRainbowMarquee(anyWorking)
    val localSheetOpen = hostFilterSheetOpen || actionHost != null || actionSession != null
    val captureParentBackdrop = rememberBackdropCapture(captureSheetBackdrop || localSheetOpen)

    Surface(
        Modifier.fillMaxSize().frostSource(hazeState, captureParentBackdrop),
        color = scheme.background,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight
            val useTwoColumns = isLandscape && maxWidth >= 600.dp
            val onSearchButton: () -> Unit = {
                if (searchOpen) closeSearch() else searchOpen = true
            }

            if (hosts.isEmpty()) {
                if (isLandscape) {
                    Row(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Start),
                                ),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(Modifier.widthIn(max = HOME_MAX_WIDTH).fillMaxSize()) {
                                EmptyHomeState(
                                    onAddHost = onAddHost,
                                    onScanQr = onScanQr,
                                    onStartShowcase = onStartShowcase,
                                    isLandscape = true,
                                )
                            }
                        }
                        HomeLandscapeRail(
                            activeOnly = false,
                            searchOpen = false,
                            hasUnreadAttention = false,
                            hasWorking = false,
                            hostFilterMode = HostFilterMode.ALL,
                            showFilterControls = false,
                            onSettings = onOpenSettings,
                            onSearch = {},
                            onHostFilter = {},
                            onEyeTap = {},
                            onEyeLongPress = onOpenActivityDrawer,
                        )
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = HOME_MAX_WIDTH).fillMaxSize()) {
                            EmptyHomeState(
                                onAddHost = onAddHost,
                                onScanQr = onScanQr,
                                onStartShowcase = onStartShowcase,
                                isLandscape = false,
                            )
                            HomeFloatingDock(
                                activeOnly = false,
                                hasUnreadAttention = false,
                                hasWorking = false,
                                hostFilterMode = HostFilterMode.ALL,
                                showFilterControls = false,
                                haze = null,
                                onSettings = onOpenSettings,
                                onSearch = {},
                                onHostFilter = {},
                                onEyeTap = {},
                                onEyeLongPress = onOpenActivityDrawer,
                                modifier =
                                    Modifier.align(Alignment.BottomCenter)
                                        .windowInsetsPadding(
                                            WindowInsets.safeDrawing.only(
                                                WindowInsetsSides.Horizontal,
                                            ),
                                        ),
                            )
                        }
                    }
                }
            } else {
                val filteredHosts =
                    remember(hosts, query, activeOnly, hostFilter) {
                        HomeCatalog.filter(hosts, query, activeOnly, hostFilter)
                    }
                val listState = rememberLazyListState()
                val gridState = rememberLazyStaggeredGridState()
                val navBottom =
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val motion = LocalMotionEnabled.current

                fun toggleHost(host: HomeHostItem, hostExpanded: Boolean) {
                    if (host.status.connected || host.sessions.isNotEmpty()) {
                        collapsedHosts =
                            if (hostExpanded) collapsedHosts + host.server.id
                            else collapsedHosts - host.server.id
                        if (!host.status.connected && !host.connectionRequested) {
                            onConnectHost(host.server)
                        }
                    } else {
                        onConnectHost(host.server)
                    }
                }

                fun toggleSession(
                    host: HomeHostItem,
                    sessionItem: HomeSessionItem,
                    sKey: String,
                    sessionExpanded: Boolean,
                ) {
                    if (!host.status.connected) {
                        onOpenSession(host.server, sessionItem.session.id)
                    } else if (!sessionItem.loaded && sessionItem.tabs.isEmpty()) {
                        onOpenSession(host.server, sessionItem.session.id)
                    } else {
                        collapsedSessions =
                            if (sessionExpanded) collapsedSessions + sKey
                            else collapsedSessions - sKey
                    }
                }

                val listContentPadding =
                    PaddingValues(
                        start = HOME_PAGE_PADDING,
                        end = HOME_PAGE_PADDING,
                        top = if (searchOpen || activeOnly) 4.dp else 10.dp,
                        bottom =
                            when {
                                isLandscape -> navBottom + 20.dp
                                searchOpen -> 20.dp
                                else -> navBottom + 104.dp
                            },
                    )

                @Composable
                fun HostsPane(modifier: Modifier = Modifier) {
                    Column(
                        modifier
                            .then(
                                if (isLandscape) Modifier
                                else Modifier.widthIn(max = HOME_MAX_WIDTH),
                            )
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    if (isLandscape) {
                                        WindowInsetsSides.Top
                                    } else {
                                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                    },
                                ),
                            )
                            .imePadding(),
                    ) {
                        AnimatedVisibility(
                            visible = searchOpen,
                            enter =
                                if (motion) fadeIn() + expandVertically() else EnterTransition.None,
                            exit =
                                if (motion) fadeOut() + shrinkVertically() else ExitTransition.None,
                        ) {
                            HomeSearchBar(
                                query = query,
                                focusRequester = searchFocus,
                                onQueryChange = { query = it },
                                onClose = closeSearch,
                            )
                        }
                        AnimatedVisibility(
                            visible = activeOnly && !searchOpen,
                            enter =
                                if (motion) fadeIn() + expandVertically() else EnterTransition.None,
                            exit =
                                if (motion) fadeOut() + shrinkVertically() else ExitTransition.None,
                        ) {
                            ActiveFilterBanner(
                                onOpenActivity = onOpenActivityDrawer,
                                onClear = { activeOnly = false },
                            )
                        }

                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (useTwoColumns) {
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Fixed(2),
                                    modifier = Modifier.fillMaxSize().testTag("Home list"),
                                    state = gridState,
                                    contentPadding = listContentPadding,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalItemSpacing = 12.dp,
                                ) {
                                    if (filteredHosts.size >= 2) {
                                        filteredHosts.forEach { host ->
                                            val hostExpanded =
                                                host.server.id !in collapsedHosts ||
                                                    searchOpen ||
                                                    activeOnly
                                            item(key = "host-card:${host.server.id}") {
                                                Column(Modifier.fillMaxWidth()) {
                                                    HomeHostHeaderSection(
                                                        host = host,
                                                        expanded = hostExpanded,
                                                        networkAvailable = networkAvailable,
                                                        networkConfigError = networkConfigError,
                                                        onToggle = {
                                                            toggleHost(host, hostExpanded)
                                                        },
                                                        onMenu = { actionHost = host },
                                                        onRetry = { onRetryHost(host.server) },
                                                        onOpenNetwork = {
                                                            onOpenNetwork(host.server)
                                                        },
                                                        onOpenForwards = {
                                                            onOpenPortForwards(host.server)
                                                        },
                                                    )
                                                    if (hostExpanded) {
                                                        host.sessions.forEach { sessionItem ->
                                                            val sKey =
                                                                sessionKey(
                                                                    host.server.id,
                                                                    sessionItem.session.id,
                                                                )
                                                            val sessionExpanded =
                                                                sKey !in collapsedSessions ||
                                                                    searchOpen ||
                                                                    activeOnly
                                                            HomeSessionBlock(
                                                                host = host,
                                                                sessionItem = sessionItem,
                                                                sessionExpanded = sessionExpanded,
                                                                marquee = marquee,
                                                                tabColumns = 1,
                                                                bottomSpacer = 6.dp,
                                                                onToggleSession = {
                                                                    toggleSession(
                                                                        host,
                                                                        sessionItem,
                                                                        sKey,
                                                                        sessionExpanded,
                                                                    )
                                                                },
                                                                onLongPressSession = {
                                                                    if (host.status.connected) {
                                                                        actionSession =
                                                                            host to sessionItem
                                                                    }
                                                                },
                                                                onNewTab = {
                                                                    onNewTab(
                                                                        host.server,
                                                                        sessionItem.session.id,
                                                                    )
                                                                },
                                                                onOpenSession = {
                                                                    onOpenSession(
                                                                        host.server,
                                                                        sessionItem.session.id,
                                                                    )
                                                                },
                                                                onOpenTab = { tab ->
                                                                    onOpenTab(
                                                                        host.server,
                                                                        sessionItem.session.id,
                                                                        tab,
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else if (filteredHosts.size == 1) {
                                        val host = filteredHosts.first()
                                        val hostExpanded =
                                            host.server.id !in collapsedHosts ||
                                                searchOpen ||
                                                activeOnly
                                        item(
                                            key = "host:${host.server.id}",
                                            span = StaggeredGridItemSpan.FullLine,
                                        ) {
                                            HomeHostHeaderSection(
                                                host = host,
                                                expanded = hostExpanded,
                                                networkAvailable = networkAvailable,
                                                networkConfigError = networkConfigError,
                                                onToggle = { toggleHost(host, hostExpanded) },
                                                onMenu = { actionHost = host },
                                                onRetry = { onRetryHost(host.server) },
                                                onOpenNetwork = { onOpenNetwork(host.server) },
                                                onOpenForwards = {
                                                    onOpenPortForwards(host.server)
                                                },
                                            )
                                        }
                                        if (hostExpanded) {
                                            val singleSession = host.sessions.size <= 1
                                            host.sessions.forEach { sessionItem ->
                                                val sKey =
                                                    sessionKey(
                                                        host.server.id,
                                                        sessionItem.session.id,
                                                    )
                                                val sessionExpanded =
                                                    sKey !in collapsedSessions ||
                                                        searchOpen ||
                                                        activeOnly
                                                item(
                                                    key = "session-card:$sKey",
                                                    span =
                                                        if (singleSession) {
                                                            StaggeredGridItemSpan.FullLine
                                                        } else {
                                                            StaggeredGridItemSpan.SingleLane
                                                        },
                                                ) {
                                                    HomeSessionBlock(
                                                        host = host,
                                                        sessionItem = sessionItem,
                                                        sessionExpanded = sessionExpanded,
                                                        marquee = marquee,
                                                        tabColumns =
                                                            if (
                                                                singleSession &&
                                                                    sessionItem.tabs.size > 1
                                                            ) {
                                                                2
                                                            } else {
                                                                1
                                                            },
                                                        bottomSpacer = 0.dp,
                                                        onToggleSession = {
                                                            toggleSession(
                                                                host,
                                                                sessionItem,
                                                                sKey,
                                                                sessionExpanded,
                                                            )
                                                        },
                                                        onLongPressSession = {
                                                            if (host.status.connected) {
                                                                actionSession = host to sessionItem
                                                            }
                                                        },
                                                        onNewTab = {
                                                            onNewTab(
                                                                host.server,
                                                                sessionItem.session.id,
                                                            )
                                                        },
                                                        onOpenSession = {
                                                            onOpenSession(
                                                                host.server,
                                                                sessionItem.session.id,
                                                            )
                                                        },
                                                        onOpenTab = { tab ->
                                                            onOpenTab(
                                                                host.server,
                                                                sessionItem.session.id,
                                                                tab,
                                                            )
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (filteredHosts.isEmpty()) {
                                        item(
                                            key = "empty-filtered",
                                            span = StaggeredGridItemSpan.FullLine,
                                        ) {
                                            FilteredEmptyState(
                                                hostFilterMode = hostFilter.mode,
                                                activeOnly = activeOnly,
                                                onReset = {
                                                    hostFilter = HostFilter()
                                                    activeOnly = false
                                                    closeSearch()
                                                },
                                            )
                                        }
                                    }

                                    if (!searchOpen && !activeOnly) {
                                        item(
                                            key = "add-host-footer",
                                            span = StaggeredGridItemSpan.FullLine,
                                        ) {
                                            AddHostFooterCard(
                                                onAddHost = onAddHost,
                                                onScanQr = onScanQr,
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier =
                                        Modifier.fillMaxSize()
                                            .frostSource(dockHaze, !isLandscape && !searchOpen)
                                            .testTag("Home list"),
                                    state = listState,
                                    contentPadding = listContentPadding,
                                ) {
                                    filteredHosts.forEachIndexed { hostIndex, host ->
                                        val hostExpanded =
                                            host.server.id !in collapsedHosts ||
                                                searchOpen ||
                                                activeOnly
                                        item(key = "host:${host.server.id}") {
                                            if (hostIndex > 0) Spacer(Modifier.height(14.dp))
                                            HomeHostHeaderSection(
                                                host = host,
                                                expanded = hostExpanded,
                                                networkAvailable = networkAvailable,
                                                networkConfigError = networkConfigError,
                                                onToggle = { toggleHost(host, hostExpanded) },
                                                onMenu = { actionHost = host },
                                                onRetry = { onRetryHost(host.server) },
                                                onOpenNetwork = { onOpenNetwork(host.server) },
                                                onOpenForwards = {
                                                    onOpenPortForwards(host.server)
                                                },
                                            )
                                        }

                                        if (hostExpanded) {
                                            host.sessions.forEach { sessionItem ->
                                                val sKey =
                                                    sessionKey(
                                                        host.server.id,
                                                        sessionItem.session.id,
                                                    )
                                                val sessionExpanded =
                                                    sKey !in collapsedSessions ||
                                                        searchOpen ||
                                                        activeOnly
                                                item(key = "session:$sKey") {
                                                    HomeSessionBlock(
                                                        host = host,
                                                        sessionItem = sessionItem,
                                                        sessionExpanded = sessionExpanded,
                                                        marquee = marquee,
                                                        tabColumns = 1,
                                                        bottomSpacer = 6.dp,
                                                        onToggleSession = {
                                                            toggleSession(
                                                                host,
                                                                sessionItem,
                                                                sKey,
                                                                sessionExpanded,
                                                            )
                                                        },
                                                        onLongPressSession = {
                                                            if (host.status.connected) {
                                                                actionSession = host to sessionItem
                                                            }
                                                        },
                                                        onNewTab = {
                                                            onNewTab(
                                                                host.server,
                                                                sessionItem.session.id,
                                                            )
                                                        },
                                                        onOpenSession = {
                                                            onOpenSession(
                                                                host.server,
                                                                sessionItem.session.id,
                                                            )
                                                        },
                                                        onOpenTab = { tab ->
                                                            onOpenTab(
                                                                host.server,
                                                                sessionItem.session.id,
                                                                tab,
                                                            )
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (filteredHosts.isEmpty()) {
                                        item(key = "empty-filtered") {
                                            FilteredEmptyState(
                                                hostFilterMode = hostFilter.mode,
                                                activeOnly = activeOnly,
                                                onReset = {
                                                    hostFilter = HostFilter()
                                                    activeOnly = false
                                                    closeSearch()
                                                },
                                            )
                                        }
                                    }

                                    if (!searchOpen && !activeOnly) {
                                        item(key = "add-host-footer") {
                                            Spacer(Modifier.height(14.dp))
                                            AddHostFooterCard(
                                                onAddHost = onAddHost,
                                                onScanQr = onScanQr,
                                            )
                                        }
                                    }
                                }
                            }

                            if (!isLandscape && !searchOpen) {
                                HomeFloatingDock(
                                    activeOnly = activeOnly,
                                    hasUnreadAttention = attentionCount > 0,
                                    hasWorking = hasAnyActivity,
                                    hostFilterMode = hostFilter.mode,
                                    showFilterControls = true,
                                    haze = dockHaze,
                                    onSettings = onOpenSettings,
                                    onSearch = onSearchButton,
                                    onHostFilter = { hostFilterSheetOpen = true },
                                    onEyeTap = { activeOnly = !activeOnly },
                                    onEyeLongPress = onOpenActivityDrawer,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }
                    }
                }

                if (isLandscape) {
                    Row(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Start),
                                ),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            HostsPane()
                        }
                        HomeLandscapeRail(
                            activeOnly = activeOnly,
                            searchOpen = searchOpen,
                            hasUnreadAttention = attentionCount > 0,
                            hasWorking = hasAnyActivity,
                            hostFilterMode = hostFilter.mode,
                            showFilterControls = true,
                            onSettings = onOpenSettings,
                            onSearch = onSearchButton,
                            onHostFilter = { hostFilterSheetOpen = true },
                            onEyeTap = { activeOnly = !activeOnly },
                            onEyeLongPress = onOpenActivityDrawer,
                        )
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        HostsPane()
                    }
                }
            }
        }
    }

    if (hostFilterSheetOpen) {
        HostFilterSheet(
            hosts = hosts,
            filter = hostFilter,
            hazeState = hazeState,
            onMode = { next ->
                hostFilter = hostFilter.selectMode(next, hosts.map { it.server.id })
            },
            onToggleHost = { id -> hostFilter = hostFilter.toggle(id, hosts.map { it.server.id }) },
            onDismiss = { hostFilterSheetOpen = false },
        )
    }

    actionHost?.let { host ->
        HostActionsSheet(
            host = host,
            hazeState = hazeState,
            onConnect = { onConnectHost(host.server) },
            onDisconnect = { onDisconnectHost(host.server) },
            onNewSession = { onNewSession(host.server) },
            onPortForwards = { onOpenPortForwards(host.server) },
            onNetwork = { onOpenNetwork(host.server) },
            onEdit = { onEditHost(host.server) },
            onDismiss = { actionHost = null },
        )
    }

    actionSession?.let { (host, sessionItem) ->
        SessionActionsSheet(
            host = host.server,
            session = sessionItem.session,
            hazeState = hazeState,
            onNewTab = { onNewTab(host.server, sessionItem.session.id) },
            onRename = { onRenameSession(SessionTarget(host.server, sessionItem.session)) },
            onClose = { onCloseSession(SessionTarget(host.server, sessionItem.session)) },
            onDismiss = { actionSession = null },
        )
    }
}

@Composable
private fun HostHeaderRow(
    host: HomeHostItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMenu: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val connected = host.status.connected
    val connecting = host.phase in listOf("connecting", "reconnecting")
    val failed = host.phase == "error" || host.phase == "local_network_permission"
    val dotColor =
        when {
            connected -> if (dark) Color(0xFF30D158) else Color(0xFF15803D)
            connecting -> if (dark) Color(0xFFFFD60A) else Color(0xFFB45309)
            failed -> scheme.error
            else -> scheme.outline
        }
    val foldedDesc =
        stringResource(if (expanded) R.string.home_state_expanded else R.string.home_state_folded)
    val statusWord = phaseLabel(host.phase)
    val sessionSummary =
        if (host.totalSessionCount > 0) {
            " · " +
                pluralStringResource(
                    R.plurals.home_session_count,
                    host.totalSessionCount,
                    host.totalSessionCount,
                )
        } else ""
    val cachedSuffix =
        if (!connected && host.sessions.any { it.cached }) {
            " · " + stringResource(R.string.home_cached_suffix)
        } else ""

    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RexTokens.shape.tabCell)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                if (connected || host.sessions.isNotEmpty()) stateDescription = foldedDesc
            }
            .padding(start = HOME_KEY_MARK - 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (connected) scheme.surfaceContainerHigh else scheme.surfaceContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ServerGlyph(
                host.server.icon,
                Modifier.size(20.dp),
                color = if (connected) scheme.onSurface else scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(HOME_KEY_TEXT - (HOME_KEY_MARK - 6.dp) - 36.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    host.server.label,
                    style =
                        MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                if (connecting) {
                    CircularProgressIndicator(
                        Modifier.size(12.dp),
                        strokeWidth = 1.6.dp,
                        color = scheme.primary,
                    )
                } else {
                    StatusDot(color = dotColor, size = 8.dp)
                }
            }
            Text(
                text = statusWord + sessionSummary + cachedSuffix,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onMenu,
            modifier = Modifier.size(44.dp).semantics { contentDescription = host.server.label },
        ) {
            ChromeSymbol(ChromeIcon.MORE, Modifier.size(19.dp), scheme.onSurfaceVariant)
        }
        if (connected || host.sessions.isNotEmpty()) {
            FoldChevron(expanded = expanded)
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun HostTelemetryAndNotices(
    host: HomeHostItem,
    networkAvailable: Boolean?,
    networkConfigError: String?,
    onRetry: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenForwards: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val errorText =
        when {
            host.phase == "local_network_permission" ->
                stringResource(R.string.connection_allow_local_network)
            host.phase == "error" ->
                host.status.error.ifBlank { stringResource(R.string.status_failed) }
            host.phase in listOf("connecting", "reconnecting") && networkConfigError != null ->
                networkConfigError
            host.phase == "reconnecting" && networkAvailable == false ->
                stringResource(R.string.waiting_network_input_paused)
            else -> null
        }

    if (errorText != null) {
        Row(
            Modifier.fillMaxWidth()
                .padding(start = HOME_KEY_TEXT, end = 8.dp, bottom = 4.dp)
                .clip(RexTokens.shape.control)
                .background(scheme.errorContainer)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                errorText,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onErrorContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(
                    if (host.phase == "local_network_permission") R.string.allow_access
                    else R.string.retry_now,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onErrorContainer,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    val routeBadge = host.tailnetRoute
    if (routeBadge != null || host.activeForwardCount > 0) {
        Row(
            Modifier.fillMaxWidth().padding(start = HOME_KEY_TEXT, end = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (routeBadge != null) {
                val (label, fg) =
                    when (routeBadge) {
                        TailnetRouteBadge.Direct ->
                            stringResource(R.string.home_tailnet_direct) to
                                (if (dark) Color(0xFF30D158) else Color(0xFF15803D))
                        TailnetRouteBadge.PeerRelay ->
                            stringResource(R.string.home_tailnet_peer_relay) to
                                (if (dark) Color(0xFFFFD60A) else Color(0xFFB45309))
                        is TailnetRouteBadge.Derp ->
                            stringResource(R.string.home_tailnet_derp_format, routeBadge.region) to
                                (if (dark) Color(0xFFFFD60A) else Color(0xFFB45309))
                    }
                val bg = tintOver(fg, scheme.background, 0.12f)
                Box(
                    Modifier.clip(RexTokens.shape.badge)
                        .background(bg)
                        .clickable(role = Role.Button, onClick = onOpenNetwork)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(label, style = RexTokens.mono.metadata, color = fg)
                }
            }
            if (host.activeForwardCount > 0) {
                val forwardText =
                    pluralStringResource(
                        R.plurals.home_forward_count,
                        host.activeForwardCount,
                        host.activeForwardCount,
                    )
                val fg = scheme.primary
                val bg = tintOver(fg, scheme.background, 0.12f)
                Row(
                    Modifier.clip(RexTokens.shape.badge)
                        .background(bg)
                        .clickable(role = Role.Button, onClick = onOpenForwards)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ChromeSymbol(ChromeIcon.PORT_FORWARD, Modifier.size(12.dp), fg)
                    Text(forwardText, style = RexTokens.mono.metadata, color = fg)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeSessionHeaderRow(
    session: HomeSessionItem,
    connected: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onNewTab: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val haptic = LocalHapticFeedback.current
    val countLabel =
        if (session.loaded || session.tabCount > 0) {
            pluralStringResource(R.plurals.home_tab_count, session.tabCount, session.tabCount)
        } else null
    val indicatorColor =
        when {
            session.hasAttention -> if (dark) Color(0xFFFFD60A) else Color(0xFFB45309)
            session.hasWorking || session.hasUnread -> scheme.primary
            else -> null
        }

    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RexTokens.shape.control)
            .combinedClickable(
                role = Role.Button,
                onClick = onToggle,
                onLongClick = {
                    if (connected) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                },
            )
            .padding(start = HOME_KEY_MARK),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                session.session.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (indicatorColor != null) {
                Spacer(Modifier.width(7.dp))
                StatusDot(color = indicatorColor, size = 6.dp)
            }
            if (countLabel != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (connected) {
            val newTabDesc = stringResource(R.string.home_new_tab)
            IconButton(
                onClick = onNewTab,
                modifier = Modifier.size(44.dp).semantics { contentDescription = newTabDesc },
            ) {
                Box(
                    Modifier.size(22.dp).border(1.4.dp, scheme.onSurfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    ChromeSymbol(ChromeIcon.ADD, Modifier.size(13.dp), scheme.onSurfaceVariant)
                }
            }
        }
        FoldChevron(expanded = expanded)
    }
}

@Composable
private fun HomeHostHeaderSection(
    host: HomeHostItem,
    expanded: Boolean,
    networkAvailable: Boolean?,
    networkConfigError: String?,
    onToggle: () -> Unit,
    onMenu: () -> Unit,
    onRetry: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenForwards: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        HostHeaderRow(
            host = host,
            expanded = expanded,
            onToggle = onToggle,
            onMenu = onMenu,
        )
        HostTelemetryAndNotices(
            host = host,
            networkAvailable = networkAvailable,
            networkConfigError = networkConfigError,
            onRetry = onRetry,
            onOpenNetwork = onOpenNetwork,
            onOpenForwards = onOpenForwards,
        )
    }
}

@Composable
private fun HomeSessionBlock(
    host: HomeHostItem,
    sessionItem: HomeSessionItem,
    sessionExpanded: Boolean,
    marquee: RainbowMarquee?,
    tabColumns: Int,
    bottomSpacer: Dp,
    onToggleSession: () -> Unit,
    onLongPressSession: () -> Unit,
    onNewTab: () -> Unit,
    onOpenSession: () -> Unit,
    onOpenTab: (HomeTabItem) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        HomeSessionHeaderRow(
            session = sessionItem,
            connected = host.status.connected,
            expanded = sessionExpanded,
            onToggle = onToggleSession,
            onLongPress = onLongPressSession,
            onNewTab = onNewTab,
        )
        if (sessionExpanded) {
            if (sessionItem.tabs.isEmpty()) {
                EmptySessionTabsCard(
                    loading = host.status.connected && (host.catalogLoading || !sessionItem.loaded),
                    cached = sessionItem.cached,
                    onOpen = onOpenSession,
                )
            } else {
                HomeTabGroupCard(
                    tabs = sessionItem.tabs,
                    marquee = marquee,
                    onOpenTab = onOpenTab,
                    columns = tabColumns,
                )
            }
            if (bottomSpacer > 0.dp) Spacer(Modifier.height(bottomSpacer))
        }
    }
}

@Composable
private fun HomeTabGroupCard(
    tabs: List<HomeTabItem>,
    marquee: RainbowMarquee?,
    onOpenTab: (HomeTabItem) -> Unit,
    columns: Int = 1,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .clip(RexTokens.shape.card)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outlineVariant, RexTokens.shape.card),
    ) {
        if (columns <= 1) {
            tabs.forEachIndexed { index, tab ->
                if (index > 0) {
                    Box(
                        Modifier.padding(start = HOME_KEY_TEXT)
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(scheme.outlineVariant),
                    )
                }
                HomeTabRow(tab = tab, marquee = marquee, onClick = { onOpenTab(tab) })
            }
        } else {
            val rows = tabs.chunked(columns)
            rows.forEachIndexed { rowIndex, rowTabs ->
                if (rowIndex > 0) {
                    Box(
                        Modifier.fillMaxWidth().height(0.5.dp).background(scheme.outlineVariant),
                    )
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    for (colIndex in 0 until columns) {
                        val tab = rowTabs.getOrNull(colIndex)
                        if (tab != null) {
                            if (colIndex > 0) {
                                Box(
                                    Modifier.width(0.5.dp)
                                        .fillMaxHeight()
                                        .background(scheme.outlineVariant),
                                )
                            }
                            HomeTabRow(
                                tab = tab,
                                marquee = marquee,
                                onClick = { onOpenTab(tab) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTabRow(
    tab: HomeTabItem,
    marquee: RainbowMarquee?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val rowSurface =
        if (tab.activeInPanel) tintOver(scheme.primary, scheme.surface, 0.08f) else scheme.surface
    val programs =
        remember(tab.panes) {
            tab.panes.map { it.program }.ifEmpty { listOf(ProgramIdentity.Terminal) }
        }
    val inlinePath =
        remember(tab.directory, tab.title) {
            tab.directory
                .takeIf { it.isNotBlank() && !tab.title.contains(it) }
                ?.let { compactHomePath(it) }
        }
    val statusText =
        when (tab.attention) {
            ActivityState.BLOCKED -> stringResource(R.string.filter_attention)
            ActivityState.ERROR -> stringResource(R.string.a11y_state_failed)
            ActivityState.WORKING ->
                tab.progress?.percent?.let {
                    "${stringResource(R.string.a11y_state_working)} · $it%"
                } ?: stringResource(R.string.a11y_state_working)
            ActivityState.DONE -> if (tab.unread) stringResource(R.string.filter_finished) else null
            else -> null
        }
    val secondaryParts = buildList {
        if (tab.panes.size > 1) {
            add(pluralStringResource(R.plurals.pane_count, tab.panes.size, tab.panes.size))
        }
        if (statusText != null) add(statusText)
    }
    val secondaryLine = secondaryParts.joinToString(" · ")
    val secondaryColor =
        when (tab.attention) {
            ActivityState.BLOCKED -> if (dark) Color(0xFFFFD60A) else Color(0xFFB45309)
            ActivityState.ERROR -> scheme.error
            ActivityState.WORKING,
            ActivityState.DONE -> scheme.primary
            else -> scheme.onSurfaceVariant
        }
    val badgeDotColor =
        when (tab.attention) {
            ActivityState.BLOCKED -> if (dark) Color(0xFFFFD60A) else Color(0xFFB45309)
            ActivityState.ERROR -> scheme.error
            ActivityState.DONE -> if (tab.unread) scheme.primary else null
            ActivityState.WORKING -> scheme.primary
            else -> null
        }

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(rowSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(HOME_KEY_TEXT),
            contentAlignment = Alignment.Center,
        ) {
            if (tab.activeInPanel) {
                Box(
                    Modifier.align(Alignment.CenterStart)
                        .width(3.dp)
                        .height(24.dp)
                        .background(
                            scheme.primary,
                            RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp),
                        ),
                )
            }
            Box {
                ProgramStack(
                    programs = programs,
                    selected =
                        tab.focusedPaneIndex.coerceIn(0, (programs.size - 1).coerceAtLeast(0)),
                    framed = false,
                    fixedSlot = false,
                    marquee = if (tab.working) marquee else null,
                    isPaneWorking = { idx -> tab.panes.getOrNull(idx)?.working == true },
                    progress = tab.progress,
                )
                if (badgeDotColor != null) {
                    StatusDot(
                        color = badgeDotColor,
                        size = 8.dp,
                        ringColor = rowSurface,
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp),
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f).padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tab.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (inlinePath != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        inlinePath,
                        style = RexTokens.mono.metadata,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (secondaryLine.isNotEmpty()) {
                Text(
                    secondaryLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        ChromeSymbol(ChromeIcon.RIGHT, Modifier.size(16.dp), scheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptySessionTabsCard(
    loading: Boolean,
    cached: Boolean,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val message =
        when {
            loading -> stringResource(R.string.home_loading_tabs)
            cached -> stringResource(R.string.home_tap_to_open_session)
            else -> stringResource(R.string.home_no_tabs)
        }
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RexTokens.shape.card)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outlineVariant, RexTokens.shape.card)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = HOME_KEY_MARK),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.6.dp)
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (!loading) {
            Text(
                stringResource(R.string.home_tap_to_open_session),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
            )
        }
    }
}

@Composable
private fun AddHostFooterCard(
    onAddHost: () -> Unit,
    onScanQr: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val scanLabel = stringResource(R.string.home_scan_qr)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RexTokens.shape.card)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outlineVariant, RexTokens.shape.card),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f)
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onAddHost)
                .padding(start = HOME_KEY_MARK, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.width(HOME_KEY_TEXT - HOME_KEY_MARK),
                contentAlignment = Alignment.CenterStart,
            ) {
                ChromeSymbol(ChromeIcon.ADD, Modifier.size(22.dp), scheme.primary)
            }
            Text(
                stringResource(R.string.home_add_host),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.primary,
            )
        }
        Box(
            Modifier.width(0.5.dp).height(28.dp).background(scheme.outlineVariant),
        )
        IconButton(
            onClick = onScanQr,
            modifier = Modifier.size(56.dp).semantics { contentDescription = scanLabel },
        ) {
            ChromeSymbol(ChromeIcon.QR, Modifier.size(20.dp), scheme.primary)
        }
    }
}

@Composable
private fun EmptyHomeState(
    onAddHost: () -> Unit,
    onScanQr: () -> Unit,
    onStartShowcase: (() -> Unit)?,
    isLandscape: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(
                if (isLandscape) {
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                    )
                } else {
                    WindowInsets.safeDrawing
                },
            )
            .padding(horizontal = 32.dp)
            .padding(bottom = if (isLandscape) 0.dp else 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.home_welcome_title),
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.home_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onAddHost,
                shape = RexTokens.shape.pill,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            ) {
                ChromeSymbol(ChromeIcon.ADD, Modifier.size(18.dp), scheme.onPrimary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_add_host))
            }
            OutlinedButton(
                onClick = onScanQr,
                shape = RexTokens.shape.pill,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                ChromeSymbol(ChromeIcon.QR, Modifier.size(18.dp), scheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.home_scan_qr))
            }
        }
        if (onStartShowcase != null) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onStartShowcase) { Text(stringResource(R.string.try_preview)) }
        }
    }
}

@Composable
private fun FilteredEmptyState(
    hostFilterMode: HostFilterMode,
    activeOnly: Boolean,
    onReset: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val text =
        stringResource(
            when {
                hostFilterMode == HostFilterMode.ONLINE && !activeOnly ->
                    R.string.home_no_online_hosts
                hostFilterMode == HostFilterMode.SELECTED && !activeOnly ->
                    R.string.home_no_selected_hosts
                activeOnly -> R.string.home_no_active_tabs
                else -> R.string.home_no_matches
            },
        )
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onReset) { Text(stringResource(R.string.home_reset_filters)) }
    }
}

@Composable
private fun ActiveFilterBanner(
    onOpenActivity: () -> Unit,
    onClear: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = HOME_PAGE_PADDING, vertical = 6.dp)
            .clip(RexTokens.shape.pill)
            .background(scheme.secondaryContainer)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChromeSymbol(ChromeIcon.EYE, Modifier.size(16.dp), scheme.onSecondaryContainer)
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.home_eye_active_banner),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onOpenActivity,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        ) {
            Text(
                stringResource(R.string.home_open_activity_drawer),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )
        }
        IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
            ChromeSymbol(ChromeIcon.CLOSE, Modifier.size(15.dp), scheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun HomeSearchBar(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val backLabel = stringResource(R.string.home_back_to_overview)
    val clearLabel = stringResource(R.string.home_clear_search)
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = HOME_PAGE_PADDING, vertical = 8.dp)
            .height(54.dp)
            .clip(RexTokens.shape.pill)
            .background(scheme.surface)
            .border(0.5.dp, scheme.outlineVariant, RexTokens.shape.pill)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(46.dp).semantics { contentDescription = backLabel },
        ) {
            ChromeSymbol(ChromeIcon.LEFT, Modifier.size(20.dp), scheme.onSurface)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    stringResource(R.string.home_search_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(46.dp).semantics { contentDescription = clearLabel },
            ) {
                ChromeSymbol(ChromeIcon.CLOSE, Modifier.size(18.dp), scheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeFloatingDock(
    activeOnly: Boolean,
    hasUnreadAttention: Boolean,
    hasWorking: Boolean,
    hostFilterMode: HostFilterMode,
    showFilterControls: Boolean,
    haze: HazeState?,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onHostFilter: () -> Unit,
    onEyeTap: () -> Unit,
    onEyeLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = hostFilterMode != HostFilterMode.ALL

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = HOME_PAGE_PADDING, vertical = 16.dp)
            .testTag("Home bottom dock"),
    ) {
        HomeSettingsButton(
            haze = haze,
            onClick = onSettings,
            modifier = Modifier.align(Alignment.BottomStart),
        )

        if (showFilterControls) {
            Row(
                Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HomeSearchFilterPill(
                    vertical = false,
                    searchActive = false,
                    filtered = filtered,
                    haze = haze,
                    onSearch = onSearch,
                    onHostFilter = onHostFilter,
                )
                HomeEyeButton(
                    activeOnly = activeOnly,
                    hasUnreadAttention = hasUnreadAttention,
                    hasWorking = hasWorking,
                    haze = haze,
                    onTap = onEyeTap,
                    onLongPress = onEyeLongPress,
                )
            }
        }
    }
}

@Composable
private fun HomeLandscapeRail(
    activeOnly: Boolean,
    searchOpen: Boolean,
    hasUnreadAttention: Boolean,
    hasWorking: Boolean,
    hostFilterMode: HostFilterMode,
    showFilterControls: Boolean,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onHostFilter: () -> Unit,
    onEyeTap: () -> Unit,
    onEyeLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = hostFilterMode != HostFilterMode.ALL

    BoxWithConstraints(
        modifier
            .fillMaxHeight()
            .windowInsetsPadding(
                WindowInsets.systemBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
            )
            .width(HOME_RAIL_WIDTH)
            .testTag("Home landscape rail"),
    ) {
        val needsScroll = maxHeight < 280.dp
        val spacingArrangement =
            if (needsScroll) Arrangement.spacedBy(12.dp) else Arrangement.SpaceBetween
        Column(
            Modifier.fillMaxWidth()
                .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .heightIn(min = maxHeight)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = spacingArrangement,
        ) {
            if (showFilterControls) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HomeSearchFilterPill(
                        vertical = true,
                        searchActive = searchOpen,
                        filtered = filtered,
                        haze = null,
                        onSearch = onSearch,
                        onHostFilter = onHostFilter,
                    )
                    HomeEyeButton(
                        activeOnly = activeOnly,
                        hasUnreadAttention = hasUnreadAttention,
                        hasWorking = hasWorking,
                        haze = null,
                        onTap = onEyeTap,
                        onLongPress = onEyeLongPress,
                    )
                }
            } else {
                Spacer(Modifier.height(0.dp))
            }

            HomeSettingsButton(haze = null, onClick = onSettings)
        }
    }
}

@Composable
private fun HomeSettingsButton(
    haze: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val settingsLabel = stringResource(R.string.preferences)
    Box(
        modifier
            .size(56.dp)
            .floatingPlate(haze, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = settingsLabel }
            .testTag("Home settings button"),
        contentAlignment = Alignment.Center,
    ) {
        ChromeSymbol(ChromeIcon.SETTINGS, Modifier.size(23.dp), scheme.onSurface)
    }
}

@Composable
private fun HomeSearchFilterPill(
    vertical: Boolean,
    searchActive: Boolean,
    filtered: Boolean,
    haze: HazeState?,
    onSearch: () -> Unit,
    onHostFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val searchLabel = stringResource(R.string.home_search_action)
    val filterLabel = stringResource(R.string.home_host_filter_title)

    @Composable
    fun SearchSegment() {
        Box(
            Modifier.size(48.dp)
                .clip(CircleShape)
                .then(
                    if (searchActive) Modifier.background(scheme.secondaryContainer) else Modifier,
                )
                .clickable(role = Role.Button, onClick = onSearch)
                .semantics { contentDescription = searchLabel }
                .testTag("Home search button"),
            contentAlignment = Alignment.Center,
        ) {
            ChromeSymbol(
                ChromeIcon.SEARCH,
                Modifier.size(21.dp),
                if (searchActive) scheme.primary else scheme.onSurface,
            )
        }
    }

    @Composable
    fun FilterSegment() {
        Box(
            Modifier.size(48.dp)
                .clip(CircleShape)
                .then(
                    if (filtered) Modifier.background(scheme.secondaryContainer) else Modifier,
                )
                .clickable(role = Role.Button, onClick = onHostFilter)
                .semantics { contentDescription = filterLabel }
                .testTag("Home filter button"),
            contentAlignment = Alignment.Center,
        ) {
            ChromeSymbol(
                ChromeIcon.FILTER,
                Modifier.size(20.dp),
                if (filtered) scheme.primary else scheme.onSurface,
            )
        }
    }

    if (vertical) {
        Column(
            modifier
                .width(56.dp)
                .floatingPlate(haze, RexTokens.shape.pill)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SearchSegment()
            FilterSegment()
        }
    } else {
        Row(
            modifier
                .height(56.dp)
                .floatingPlate(haze, RexTokens.shape.pill)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchSegment()
            FilterSegment()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeEyeButton(
    activeOnly: Boolean,
    hasUnreadAttention: Boolean,
    hasWorking: Boolean,
    haze: HazeState?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val haptic = LocalHapticFeedback.current
    val eyeLabel = stringResource(R.string.home_eye_filter)

    Box(modifier) {
        Box(
            Modifier.size(56.dp)
                .floatingPlate(
                    haze = haze,
                    shape = CircleShape,
                    active = activeOnly,
                )
                .combinedClickable(
                    role = Role.Button,
                    onClick = onTap,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                )
                .semantics { contentDescription = eyeLabel }
                .testTag("Home eye button"),
            contentAlignment = Alignment.Center,
        ) {
            ChromeSymbol(
                ChromeIcon.EYE,
                Modifier.size(22.dp),
                if (activeOnly) scheme.primary else scheme.onSurface,
            )
        }
        if (!activeOnly && (hasUnreadAttention || hasWorking)) {
            val dotTint =
                if (hasUnreadAttention) {
                    if (dark) Color(0xFFFFD60A) else Color(0xFFB45309)
                } else scheme.primary
            StatusDot(
                color = dotTint,
                size = 9.dp,
                ringColor = scheme.surfaceContainerHigh,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-7).dp, y = 7.dp),
            )
        }
    }
}

@Composable
private fun Modifier.floatingPlate(
    haze: HazeState?,
    shape: Shape,
    active: Boolean = false,
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalTerminalPalette.current.dark
    val tint = if (active) scheme.secondaryContainer else scheme.surfaceContainerHigh
    val elevated =
        shadow(
            elevation = if (dark) 0.dp else 6.dp,
            shape = shape,
            clip = false,
        )
    return if (haze != null) {
        elevated.paneFrost(
            haze = haze,
            shape = shape,
            active = active,
            tint = tint,
            opacity = 0.78f,
        )
    } else {
        elevated
            .clip(shape)
            .background(tint)
            .border(RexTokens.frost.edgeWidth, scheme.outlineVariant, shape)
    }
}

@Composable
private fun FoldChevron(expanded: Boolean) {
    val motion = LocalMotionEnabled.current
    val rotation by
        animateFloatAsState(
            targetValue = if (expanded) 0f else -90f,
            animationSpec = if (motion) RexTokens.motion.fastSpatial() else snap(),
            label = "FoldChevron",
        )
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        ChromeSymbol(
            ChromeIcon.CHEVRON,
            Modifier.size(18.dp).rotate(rotation),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusDot(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    ringColor: Color? = null,
) {
    if (ringColor != null) {
        Box(
            modifier.size(size + 4.dp).clip(CircleShape).background(ringColor),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(size).clip(CircleShape).background(color))
        }
    } else {
        Box(modifier.size(size).clip(CircleShape).background(color))
    }
}

@Composable
private fun HostFilterSheet(
    hosts: List<HomeHostItem>,
    filter: HostFilter,
    hazeState: HazeState?,
    onMode: (HostFilterMode) -> Unit,
    onToggleHost: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDrawer(
        title = stringResource(R.string.home_host_filter_title),
        closeDescription = stringResource(R.string.close),
        onClose = onDismiss,
        hazeState = hazeState,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(compact = false) {
                Column(Modifier.fillMaxWidth()) {
                    HostFilterMode.entries.forEachIndexed { index, mode ->
                        if (index > 0) SettingsDivider()
                        val label =
                            stringResource(
                                when (mode) {
                                    HostFilterMode.ALL -> R.string.home_host_filter_all
                                    HostFilterMode.ONLINE -> R.string.home_host_filter_online
                                    HostFilterMode.SELECTED -> R.string.home_host_filter_selected
                                },
                            )
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .selectable(
                                    selected = filter.mode == mode,
                                    role = Role.RadioButton,
                                    onClick = { onMode(mode) },
                                )
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = filter.mode == mode, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(label, style = SettingsType.row)
                        }
                    }
                }
            }

            SettingsSection(stringResource(R.string.home_host_filter_choose), compact = false) {
                hosts.forEachIndexed { index, host ->
                    if (index > 0) SettingsDivider()
                    val checked = filter.isSelected(host.server.id)
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = { onToggleHost(host.server.id) },
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                host.server.label,
                                style = SettingsType.row,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                phaseLabel(host.phase),
                                style = SettingsType.detail,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostActionsSheet(
    host: HomeHostItem,
    hazeState: HazeState?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onNewSession: () -> Unit,
    onPortForwards: () -> Unit,
    onNetwork: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    fun dispatch(block: () -> Unit) {
        onDismiss()
        block()
    }
    SettingsDrawer(
        title = host.server.label,
        closeDescription = stringResource(R.string.close),
        onClose = onDismiss,
        hazeState = hazeState,
        subtitle = host.server.endpoint,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(compact = false) {
                Column(Modifier.fillMaxWidth()) {
                    if (host.status.connected) {
                        ActionSheetRow(
                            label = stringResource(R.string.new_session),
                            icon = ChromeIcon.ADD,
                            onClick = { dispatch(onNewSession) },
                        )
                        SettingsDivider()
                    } else {
                        ActionSheetRow(
                            label = stringResource(R.string.connect),
                            icon = ChromeIcon.PLAY,
                            tint = scheme.primary,
                            onClick = { dispatch(onConnect) },
                        )
                        SettingsDivider()
                    }
                    ActionSheetRow(
                        label = stringResource(R.string.port_forwarding),
                        icon = ChromeIcon.PORT_FORWARD,
                        onClick = { dispatch(onPortForwards) },
                    )
                    SettingsDivider()
                    ActionSheetRow(
                        label = stringResource(R.string.network),
                        icon = ChromeIcon.SERVER,
                        onClick = { dispatch(onNetwork) },
                    )
                    SettingsDivider()
                    ActionSheetRow(
                        label = stringResource(R.string.edit_server_action),
                        icon = ChromeIcon.EDIT,
                        onClick = { dispatch(onEdit) },
                    )
                }
            }
            if (host.status.maintained || host.connectionRequested) {
                SettingsCard(compact = false) {
                    ActionSheetRow(
                        label = stringResource(R.string.disconnect),
                        icon = ChromeIcon.UNPLUG,
                        tint = scheme.error,
                        onClick = { dispatch(onDisconnect) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionActionsSheet(
    host: ServerProfile,
    session: SessionItem,
    hazeState: HazeState?,
    onNewTab: () -> Unit,
    onRename: () -> Unit,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    fun dispatch(block: () -> Unit) {
        onDismiss()
        block()
    }
    SettingsDrawer(
        title = session.label,
        closeDescription = stringResource(R.string.close),
        onClose = onDismiss,
        hazeState = hazeState,
        subtitle = host.label,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(compact = false) {
                Column(Modifier.fillMaxWidth()) {
                    ActionSheetRow(
                        label = stringResource(R.string.home_new_tab),
                        icon = ChromeIcon.ADD,
                        onClick = { dispatch(onNewTab) },
                    )
                    SettingsDivider()
                    ActionSheetRow(
                        label = stringResource(R.string.rename_session),
                        icon = ChromeIcon.EDIT,
                        onClick = { dispatch(onRename) },
                    )
                }
            }
            SettingsCard(compact = false) {
                ActionSheetRow(
                    label = stringResource(R.string.close_session),
                    icon = ChromeIcon.CLOSE,
                    tint = scheme.error,
                    onClick = { dispatch(onClose) },
                )
            }
        }
    }
}

@Composable
private fun ActionSheetRow(
    label: String,
    icon: ChromeIcon,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChromeSymbol(
            icon,
            Modifier.size(20.dp),
            if (tint == MaterialTheme.colorScheme.onSurface) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else tint,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.weight(1f),
        )
    }
}
