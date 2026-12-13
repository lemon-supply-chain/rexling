package dev.lemon.rex

import android.content.SharedPreferences
import androidx.compose.runtime.saveable.Saver
import androidx.core.content.edit
import java.net.URI
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

internal enum class AppRoute {
    HOME,
    PANEL,
}

internal enum class HostFilterMode {
    ALL,
    ONLINE,
    SELECTED,
}

/**
 * A view projection over saved servers on Home; never disconnects or alters background monitors.
 */
internal data class HostFilter(
    val mode: HostFilterMode = HostFilterMode.ALL,
    val selectedIds: Set<String>? = null,
) {
    fun includes(serverId: String, connected: Boolean): Boolean =
        when (mode) {
            HostFilterMode.ALL -> true
            HostFilterMode.ONLINE -> connected
            HostFilterMode.SELECTED -> isSelected(serverId)
        }

    fun isSelected(serverId: String): Boolean = selectedIds?.contains(serverId) ?: true

    fun selectMode(next: HostFilterMode, allIds: Collection<String>): HostFilter =
        copy(
            mode = next,
            selectedIds =
                if (next == HostFilterMode.SELECTED && selectedIds == null) allIds.toSet()
                else selectedIds,
        )

    fun toggle(serverId: String, allIds: Collection<String>): HostFilter {
        val current = selectedIds ?: allIds.toSet()
        return copy(
            mode = HostFilterMode.SELECTED,
            selectedIds = if (serverId in current) current - serverId else current + serverId,
        )
    }

    companion object {
        val Saver: Saver<HostFilter, List<String>> =
            Saver(
                save = { filter ->
                    listOf(
                        filter.mode.name,
                        if (filter.selectedIds == null) "all" else "selected",
                    ) + filter.selectedIds.orEmpty()
                },
                restore = { raw ->
                    HostFilter(
                        mode =
                            HostFilterMode.entries.firstOrNull { it.name == raw.firstOrNull() }
                                ?: HostFilterMode.ALL,
                        selectedIds =
                            if (raw.getOrNull(1) == "selected") raw.drop(2).toSet() else null,
                    )
                },
            )
    }
}

internal sealed interface TailnetRouteBadge {
    data object Direct : TailnetRouteBadge

    data object PeerRelay : TailnetRouteBadge

    data class Derp(val region: String) : TailnetRouteBadge
}

internal data class HomePaneItem(
    val id: String,
    val label: String,
    val program: ProgramIdentity,
    val title: String,
    val directory: String,
    val working: Boolean = false,
    val progress: TerminalProgress? = null,
    val activity: ActivityState? = null,
    val unread: Boolean = false,
)

internal data class HomeTabItem(
    val windowId: String,
    val title: String,
    val directory: String,
    val panes: List<HomePaneItem>,
    val focusedPaneIndex: Int = 0,
    val primaryPaneId: String = panes.getOrNull(focusedPaneIndex)?.id.orEmpty(),
    val working: Boolean = false,
    val attention: ActivityState? = null,
    val unread: Boolean = false,
    val progress: TerminalProgress? = null,
    val activeInPanel: Boolean = false,
    val cached: Boolean = false,
) {
    val hasLiveActivity: Boolean
        get() =
            working ||
                attention == ActivityState.BLOCKED ||
                attention == ActivityState.ERROR ||
                (attention == ActivityState.DONE && unread)
}

internal data class HomeSessionItem(
    val session: SessionItem,
    val tabs: List<HomeTabItem>,
    val tabCount: Int = tabs.size,
    val loaded: Boolean = true,
    val cached: Boolean = false,
    val hasWorking: Boolean = false,
    val hasAttention: Boolean = false,
    val hasUnread: Boolean = false,
) {
    val hasLiveActivity: Boolean
        get() = hasWorking || hasAttention || hasUnread || tabs.any { it.hasLiveActivity }
}

internal data class HomeHostItem(
    val server: ServerProfile,
    val status: ServerStatus,
    val connectionRequested: Boolean,
    val sessions: List<HomeSessionItem>,
    val totalSessionCount: Int = sessions.size,
    val tailnetRoute: TailnetRouteBadge? = null,
    val activeForwardCount: Int = 0,
    val catalogLoading: Boolean = false,
) {
    val phase: String
        get() =
            if (connectionRequested && status.phase in listOf("disconnected", "paused")) {
                "connecting"
            } else status.phase

    val hasLiveActivity: Boolean
        get() = sessions.any { it.hasLiveActivity }
}

/**
 * Presentation-only cache of each server's last-known session and tab hierarchy for offline display
 * and instant initial rendering while passive catalog scans complete. Never carries live activity,
 * control ownership, or terminal screen data.
 */
internal class HomeTopologyCache(private val preferences: SharedPreferences? = null) {
    internal data class CachedPane(
        val id: String,
        val label: String,
        val program: ProgramIdentity,
        val title: String,
        val directory: String,
    )

    internal data class CachedTab(
        val windowId: String,
        val label: String,
        val panes: List<CachedPane>,
    )

    internal data class CachedSession(
        val id: String,
        val label: String,
        val tabs: List<CachedTab>,
    )

    private val byEndpoint = linkedMapOf<String, List<CachedSession>>()

    init {
        decode(preferences?.getString(PREF_KEY, null))
    }

    fun sessions(endpoint: String): List<CachedSession> = byEndpoint[endpoint].orEmpty()

    fun forget(endpoint: String) {
        if (byEndpoint.remove(endpoint) != null) persist()
    }

    fun observe(endpoint: String, sessions: List<HomeSessionItem>): Boolean {
        if (endpoint.isBlank() || sessions.isEmpty()) return false
        val previous = byEndpoint[endpoint].orEmpty().associateBy { it.id }
        val updated =
            sessions.take(MAX_SESSIONS).map { item ->
                val oldTabs = previous[item.session.id]?.tabs.orEmpty()
                val tabs =
                    if (item.loaded || item.tabs.isNotEmpty()) {
                        item.tabs.take(MAX_TABS).map { tab ->
                            CachedTab(
                                windowId = tab.windowId.take(128),
                                label = tab.title.take(160),
                                panes =
                                    tab.panes.take(MAX_PANES).map { pane ->
                                        val cleanProgram =
                                            pane.program
                                                .takeUnless { it.pending }
                                                ?.copy(candidates = emptyList())
                                                ?: ProgramIdentity.Terminal
                                        CachedPane(
                                            id = pane.id.take(128),
                                            label = pane.label.take(160),
                                            program = cleanProgram,
                                            title = pane.title.take(160),
                                            directory = pane.directory.take(512),
                                        )
                                    },
                            )
                        }
                    } else oldTabs
                CachedSession(
                    id = item.session.id.take(128),
                    label = item.session.label.take(160),
                    tabs = tabs,
                )
            }
        if (byEndpoint[endpoint] == updated) return false
        byEndpoint.remove(endpoint)
        byEndpoint[endpoint] = updated
        while (byEndpoint.size > MAX_ENDPOINTS) {
            byEndpoint.remove(byEndpoint.keys.first())
        }
        persist()
        return true
    }

    private fun persist() {
        val prefs = preferences ?: return
        val root = JSONObject()
        byEndpoint.forEach { (endpoint, sessions) ->
            root.put(
                endpoint,
                JSONArray(
                    sessions.map { s ->
                        JSONObject()
                            .put("id", s.id)
                            .put("label", s.label)
                            .put(
                                "tabs",
                                JSONArray(
                                    s.tabs.map { t ->
                                        JSONObject()
                                            .put("window", t.windowId)
                                            .put("label", t.label)
                                            .put(
                                                "panes",
                                                JSONArray(
                                                    t.panes.map { p ->
                                                        JSONObject()
                                                            .put("id", p.id)
                                                            .put("label", p.label)
                                                            .put("kind", p.program.kind.name)
                                                            .put("programLabel", p.program.label)
                                                            .put("executable", p.program.executable)
                                                            .put("title", p.title)
                                                            .put("directory", p.directory)
                                                    },
                                                ),
                                            )
                                    },
                                ),
                            )
                    },
                ),
            )
        }
        prefs.edit { putString(PREF_KEY, root.toString()) }
    }

    private fun decode(raw: String?) {
        if (raw.isNullOrBlank() || raw.length > 1_500_000) return
        runCatching {
            val root = JSONObject(raw)
            root.keys().asSequence().take(MAX_ENDPOINTS).forEach { endpoint ->
                val sessionArr = root.optJSONArray(endpoint) ?: return@forEach
                val sessions =
                    (0 until minOf(sessionArr.length(), MAX_SESSIONS)).mapNotNull { sIdx ->
                        val sObj = sessionArr.optJSONObject(sIdx) ?: return@mapNotNull null
                        val sId = sObj.optString("id")
                        if (sId.isBlank()) return@mapNotNull null
                        val tabArr = sObj.optJSONArray("tabs")
                        val tabs =
                            if (tabArr == null) emptyList()
                            else
                                (0 until minOf(tabArr.length(), MAX_TABS)).mapNotNull { tIdx ->
                                    val tObj = tabArr.optJSONObject(tIdx) ?: return@mapNotNull null
                                    val paneArr = tObj.optJSONArray("panes")
                                    val panes =
                                        if (paneArr == null) emptyList()
                                        else
                                            (0 until minOf(paneArr.length(), MAX_PANES))
                                                .mapNotNull { pIdx ->
                                                    val pObj =
                                                        paneArr.optJSONObject(pIdx)
                                                            ?: return@mapNotNull null
                                                    val pId = pObj.optString("id")
                                                    if (pId.isBlank()) return@mapNotNull null
                                                    val program = runCatching {
                                                        ProgramIdentity(
                                                            ProgramKind.valueOf(
                                                                pObj.optString(
                                                                    "kind",
                                                                    "TERMINAL",
                                                                ),
                                                            ),
                                                            pObj
                                                                .optString(
                                                                    "programLabel",
                                                                    "Terminal",
                                                                )
                                                                .take(80),
                                                            pObj.optString("executable").take(80),
                                                        )
                                                    }
                                                        .getOrDefault(ProgramIdentity.Terminal)
                                                    CachedPane(
                                                        id = pId,
                                                        label = pObj.optString("label"),
                                                        program = program,
                                                        title = pObj.optString("title"),
                                                        directory = pObj.optString("directory"),
                                                    )
                                                }
                                    CachedTab(
                                        windowId = tObj.optString("window"),
                                        label = tObj.optString("label"),
                                        panes = panes,
                                    )
                                }
                        CachedSession(
                            id = sId,
                            label = sObj.optString("label", "Session"),
                            tabs = tabs,
                        )
                    }
                if (sessions.isNotEmpty()) byEndpoint[endpoint] = sessions
            }
        }
    }

    companion object {
        private const val PREF_KEY = "home_topology_cache"
        private const val MAX_ENDPOINTS = 16
        private const val MAX_SESSIONS = 12
        private const val MAX_TABS = 24
        private const val MAX_PANES = 8
    }
}

internal object HomeCatalog {
    internal data class ServerSnapshot(
        val server: ServerProfile,
        val status: ServerStatus,
        val connectionRequested: Boolean,
        val state: AppState,
        val orderedWindows: List<WindowItem>,
        val focusedPaneIndex: (WindowItem) -> Int = { 0 },
        val activitySource: ActivitySource? = null,
        val route: ServerNetworkRoute = ServerNetworkRoute.PHONE,
        val activeForwardCount: Int = 0,
        val isActiveServer: Boolean = false,
    )

    fun resolveTailnetRoute(
        endpoint: String,
        route: ServerNetworkRoute,
        tailscaleStatus: JSONObject?,
    ): TailnetRouteBadge? {
        if (route != ServerNetworkRoute.BUILTIN) return null
        val ts = tailscaleStatus ?: return null
        if (ts.optString("BackendState") != "Running") return null
        val host =
            runCatching { URI(endpoint).host?.lowercase(Locale.ROOT)?.trimEnd('.') }
                .getOrNull()
                ?.takeIf { it.isNotBlank() } ?: return null
        val peers = ts.optJSONObject("Peer") ?: return null
        for (peerId in peers.keys()) {
            val peer = peers.optJSONObject(peerId) ?: continue
            val dns = peer.optString("DNSName").trimEnd('.').lowercase(Locale.ROOT)
            val hostName = peer.optString("HostName").lowercase(Locale.ROOT)
            val ips =
                peer.optJSONArray("TailscaleIPs")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it).lowercase(Locale.ROOT) }
                } ?: emptyList()
            val matches =
                (dns.isNotBlank() && (host == dns || dns.startsWith("$host."))) ||
                    (hostName.isNotBlank() && host == hostName) ||
                    host in ips
            if (!matches) continue
            if (!peer.optBoolean("Online", true) && !peer.optBoolean("Active", false)) return null
            return when {
                peer.optString("CurAddr").isNotBlank() -> TailnetRouteBadge.Direct
                peer.optString("PeerRelay").isNotBlank() -> TailnetRouteBadge.PeerRelay
                peer.optString("Relay").isNotBlank() ->
                    TailnetRouteBadge.Derp(peer.optString("Relay").uppercase(Locale.ROOT))
                else -> null
            }
        }
        return null
    }

    fun build(
        snapshots: List<ServerSnapshot>,
        cache: HomeTopologyCache,
        tailscaleStatus: JSONObject? = null,
    ): List<HomeHostItem> = snapshots.map { snap ->
        val state = snap.state
        val connected = snap.status.connected && state.connected
        val seenKeys = snap.activitySource?.seen.orEmpty()
        val activityRecords =
            if (connected) (snap.activitySource?.items ?: state.activity) else emptyList()
        val activityByPane = activityRecords.groupBy { it.session to it.block }
        val activityBySession = activityRecords.groupBy { it.session }
        val cachedSessions = cache.sessions(snap.server.endpoint).associateBy { it.id }

        val sessions: List<HomeSessionItem> =
            if (connected) {
                val activeWindowId =
                    snap.orderedWindows
                        .firstOrNull { w -> w.blocks.any { it.id == state.selectedBlock } }
                        ?.id
                        .orEmpty()
                state.sessions.map { session ->
                    val sessionRecords = activityBySession[session.id].orEmpty()
                    val isSelectedSession = session.id == state.selectedSession
                    if (isSelectedSession && !state.creating) {
                        val tabs =
                            snap.orderedWindows.mapIndexed { windowIndex, window ->
                                buildLiveWindowTab(
                                    session = session.id,
                                    window = window,
                                    windowIndex = windowIndex,
                                    focusedIndex =
                                        snap
                                            .focusedPaneIndex(window)
                                            .coerceIn(
                                                0,
                                                (window.blocks.size - 1).coerceAtLeast(0),
                                            ),
                                    state = state,
                                    activityByPane = activityByPane,
                                    seenKeys = seenKeys,
                                    activeInPanel =
                                        snap.isActiveServer && window.id == activeWindowId,
                                )
                            }
                        summarizeSession(
                            session = session,
                            tabs = tabs,
                            tabCount = tabs.size,
                            loaded = true,
                            cached = false,
                            sessionRecords = sessionRecords,
                            seenKeys = seenKeys,
                        )
                    } else {
                        buildBackgroundSession(
                            session = session,
                            catalog = state.paneCatalog,
                            detail = state.sessionDetails[session.id],
                            cached = cachedSessions[session.id],
                            activityByPane = activityByPane,
                            sessionRecords = sessionRecords,
                            seenKeys = seenKeys,
                        )
                    }
                }
            } else {
                cache.sessions(snap.server.endpoint).map { cached ->
                    val tabs =
                        cached.tabs.mapIndexed { idx, tab ->
                            val panes =
                                tab.panes.map { p ->
                                    HomePaneItem(
                                        id = p.id,
                                        label = p.label,
                                        program = p.program,
                                        title = p.title,
                                        directory = p.directory,
                                    )
                                }
                            val primary = panes.firstOrNull()
                            HomeTabItem(
                                windowId = tab.windowId,
                                title =
                                    tab.label.ifBlank {
                                        primary
                                            ?.program
                                            ?.tabTitle(
                                                "",
                                                primary.label,
                                                idx + 1,
                                                primary.title,
                                            ) ?: "Terminal ${idx + 1}"
                                    },
                                directory = primary?.directory.orEmpty(),
                                panes = panes,
                                cached = true,
                            )
                        }
                    HomeSessionItem(
                        session = SessionItem(cached.id, cached.label),
                        tabs = tabs,
                        tabCount = tabs.size,
                        loaded = tabs.isNotEmpty(),
                        cached = true,
                    )
                }
            }

        if (connected && sessions.isNotEmpty()) {
            cache.observe(snap.server.endpoint, sessions)
        }

        HomeHostItem(
            server = snap.server,
            status = snap.status,
            connectionRequested = snap.connectionRequested,
            sessions = sessions,
            totalSessionCount = sessions.size,
            tailnetRoute = resolveTailnetRoute(snap.server.endpoint, snap.route, tailscaleStatus),
            activeForwardCount = snap.activeForwardCount,
            catalogLoading = connected && state.paneCatalogLoading && state.paneCatalog == null,
        )
    }

    fun filter(
        hosts: List<HomeHostItem>,
        query: String,
        activeOnly: Boolean,
        hostFilter: HostFilter,
    ): List<HomeHostItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        return hosts.mapNotNull { host ->
            if (!hostFilter.includes(host.server.id, host.status.connected)) return@mapNotNull null
            val hostMatch =
                q.isEmpty() ||
                    host.server.label.lowercase(Locale.ROOT).contains(q) ||
                    host.server.endpoint.lowercase(Locale.ROOT).contains(q)
            val filteredSessions =
                host.sessions.mapNotNull { session ->
                    if (activeOnly && !session.hasLiveActivity) return@mapNotNull null
                    val sessionMatch =
                        hostMatch || session.session.label.lowercase(Locale.ROOT).contains(q)
                    val activeTabs =
                        if (activeOnly) session.tabs.filter { it.hasLiveActivity } else session.tabs
                    val matchingTabs =
                        if (q.isEmpty() || sessionMatch) activeTabs
                        else activeTabs.filter { tabMatches(it, q) }
                    if (!sessionMatch && matchingTabs.isEmpty()) return@mapNotNull null
                    if (activeOnly && matchingTabs.isEmpty() && session.loaded)
                        return@mapNotNull null
                    session.copy(tabs = matchingTabs)
                }
            if (filteredSessions.isEmpty() && (activeOnly || !hostMatch)) return@mapNotNull null
            host.copy(sessions = filteredSessions)
        }
    }

    private fun tabMatches(tab: HomeTabItem, query: String): Boolean {
        if (tab.title.lowercase(Locale.ROOT).contains(query)) return true
        if (tab.directory.lowercase(Locale.ROOT).contains(query)) return true
        return tab.panes.any { pane ->
            pane.title.lowercase(Locale.ROOT).contains(query) ||
                pane.label.lowercase(Locale.ROOT).contains(query) ||
                pane.directory.lowercase(Locale.ROOT).contains(query) ||
                pane.program.label.lowercase(Locale.ROOT).contains(query) ||
                pane.program.title.lowercase(Locale.ROOT).contains(query)
        }
    }

    private fun buildLiveWindowTab(
        session: String,
        window: WindowItem,
        windowIndex: Int,
        focusedIndex: Int,
        state: AppState,
        activityByPane: Map<Pair<String, String>, List<ActivityRecord>>,
        seenKeys: Set<String>,
        activeInPanel: Boolean,
    ): HomeTabItem {
        val panes =
            window.blocks.map { block ->
                val records = activityByPane[session to block.id].orEmpty()
                val topRecord = topActivityRecord(records, seenKeys)
                val working =
                    block.id in state.workingBlocks || topRecord?.state == ActivityState.WORKING
                val rawProgram = state.programs[block.id] ?: ProgramIdentity.Loading
                val program =
                    if (
                        (rawProgram.pending || rawProgram == ProgramIdentity.Terminal) &&
                            topRecord != null
                    )
                        topRecord.program
                    else rawProgram
                val unread = records.any { it.notifiable && it.key !in seenKeys }
                HomePaneItem(
                    id = block.id,
                    label = block.label,
                    program = program,
                    title = state.titles[block.id].orEmpty().ifBlank { topRecord?.title.orEmpty() },
                    directory = state.directories[block.id].orEmpty(),
                    working = working,
                    progress = state.terminalProgress[block.id],
                    activity =
                        if (
                            working &&
                                (topRecord?.state?.priority ?: Int.MAX_VALUE) >
                                    ActivityState.WORKING.priority
                        )
                            ActivityState.WORKING
                        else topRecord?.state,
                    unread = unread,
                )
            }
        val focused = panes.getOrNull(focusedIndex)
        val title =
            (focused?.program ?: ProgramIdentity.Terminal).tabTitle(
                window.label,
                focused?.label.orEmpty(),
                windowIndex + 1,
                focused?.title.orEmpty(),
            )
        val directory =
            focused?.directory?.takeIf { it.isNotBlank() }
                ?: panes.firstNotNullOfOrNull { it.directory.takeIf(String::isNotBlank) }.orEmpty()
        return summarizeTab(
            windowId = window.id,
            title = title,
            directory = directory,
            panes = panes,
            focusedPaneIndex = focusedIndex,
            activeInPanel = activeInPanel,
        )
    }

    private fun buildBackgroundSession(
        session: SessionItem,
        catalog: PaneCatalogSnapshot?,
        detail: SessionDetail?,
        cached: HomeTopologyCache.CachedSession?,
        activityByPane: Map<Pair<String, String>, List<ActivityRecord>>,
        sessionRecords: List<ActivityRecord>,
        seenKeys: Set<String>,
    ): HomeSessionItem {
        val catalogWindows =
            catalog?.windows.orEmpty().filter { it.session == session.id }.sortedBy { it.index }
        val catalogItems = catalog?.items.orEmpty().filter { it.session == session.id }

        if (catalogWindows.isNotEmpty() || catalogItems.isNotEmpty()) {
            val itemsByWindow = catalogItems.groupBy { it.window }
            val tabs =
                if (catalogWindows.isNotEmpty()) {
                    catalogWindows.mapIndexed { idx, win ->
                        val entries = itemsByWindow[win.window].orEmpty()
                        buildCatalogTab(
                            session = session.id,
                            windowId = win.window,
                            windowLabel = win.label,
                            windowIndex = idx,
                            entries = entries,
                            activityByPane = activityByPane,
                            seenKeys = seenKeys,
                        )
                    }
                } else {
                    catalogItems
                        .groupBy { entry -> entry.window.ifBlank { "pane:${entry.block}" } }
                        .entries
                        .sortedBy { (_, entries) -> entries.minOfOrNull { it.windowIndex } ?: 0 }
                        .mapIndexed { idx, (winKey, entries) ->
                            val realWindowId =
                                winKey.takeUnless { it.startsWith("pane:") }.orEmpty()
                            buildCatalogTab(
                                session = session.id,
                                windowId = realWindowId,
                                windowLabel = entries.firstOrNull()?.windowLabel.orEmpty(),
                                windowIndex = idx,
                                entries = entries,
                                activityByPane = activityByPane,
                                seenKeys = seenKeys,
                            )
                        }
                }
            return summarizeSession(
                session = session,
                tabs = tabs,
                tabCount = detail?.tabs?.takeIf { it > tabs.size } ?: tabs.size,
                loaded = true,
                cached = false,
                sessionRecords = sessionRecords,
                seenKeys = seenKeys,
            )
        }

        if (cached != null && cached.tabs.isNotEmpty()) {
            val tabs =
                cached.tabs.mapIndexed { idx, tab ->
                    val panes =
                        tab.panes.map { p ->
                            val records = activityByPane[session.id to p.id].orEmpty()
                            val top = topActivityRecord(records, seenKeys)
                            HomePaneItem(
                                id = p.id,
                                label = p.label,
                                program =
                                    if (p.program == ProgramIdentity.Terminal && top != null)
                                        top.program
                                    else p.program,
                                title = p.title.ifBlank { top?.title.orEmpty() },
                                directory = p.directory,
                                working = top?.state == ActivityState.WORKING,
                                activity = top?.state,
                                unread = records.any { it.notifiable && it.key !in seenKeys },
                            )
                        }
                    val focused = panes.firstOrNull()
                    summarizeTab(
                        windowId = tab.windowId,
                        title =
                            tab.label.ifBlank {
                                (focused?.program ?: ProgramIdentity.Terminal).tabTitle(
                                    "",
                                    focused?.label.orEmpty(),
                                    idx + 1,
                                    focused?.title.orEmpty(),
                                )
                            },
                        directory = focused?.directory.orEmpty(),
                        panes = panes,
                        focusedPaneIndex = 0,
                        activeInPanel = false,
                        cached = true,
                    )
                }
            return summarizeSession(
                session = session,
                tabs = tabs,
                tabCount = detail?.tabs ?: tabs.size,
                loaded = true,
                cached = false,
                sessionRecords = sessionRecords,
                seenKeys = seenKeys,
            )
        }

        return summarizeSession(
            session = session,
            tabs = emptyList(),
            tabCount = detail?.tabs ?: 0,
            loaded = catalog != null,
            cached = false,
            sessionRecords = sessionRecords,
            seenKeys = seenKeys,
        )
    }

    private fun buildCatalogTab(
        session: String,
        windowId: String,
        windowLabel: String,
        windowIndex: Int,
        entries: List<PaneCatalogEntry>,
        activityByPane: Map<Pair<String, String>, List<ActivityRecord>>,
        seenKeys: Set<String>,
    ): HomeTabItem {
        val panes = entries.map { entry ->
            val records = activityByPane[session to entry.block].orEmpty()
            val top = topActivityRecord(records, seenKeys)
            val working = top?.state == ActivityState.WORKING
            val program =
                if (entry.program == ProgramIdentity.Terminal && top != null) top.program
                else entry.program
            val progress =
                top?.terminalProgress
                    ?: top?.progress?.let { pct ->
                        TerminalProgress(if (working) "set" else "pause", pct)
                    }
            HomePaneItem(
                id = entry.block,
                label = entry.label,
                program = program,
                title = entry.title.ifBlank { top?.title.orEmpty() },
                directory = entry.directory,
                working = working,
                progress = progress,
                activity = top?.state,
                unread = records.any { it.notifiable && it.key !in seenKeys },
            )
        }
        val primary = panes.firstOrNull()
        val title =
            (primary?.program ?: ProgramIdentity.Terminal).tabTitle(
                windowLabel,
                primary?.label.orEmpty(),
                windowIndex + 1,
                primary?.title.orEmpty(),
            )
        val directory =
            primary?.directory?.takeIf { it.isNotBlank() }
                ?: panes.firstNotNullOfOrNull { it.directory.takeIf(String::isNotBlank) }.orEmpty()
        return summarizeTab(
            windowId = windowId,
            title = title,
            directory = directory,
            panes = panes,
            focusedPaneIndex = 0,
            activeInPanel = false,
        )
    }

    private fun summarizeTab(
        windowId: String,
        title: String,
        directory: String,
        panes: List<HomePaneItem>,
        focusedPaneIndex: Int,
        activeInPanel: Boolean,
        cached: Boolean = false,
    ): HomeTabItem {
        val working = panes.any { it.working }
        val unread = panes.any { it.unread }
        val attention =
            panes
                .mapNotNull { pane ->
                    val state = pane.activity ?: return@mapNotNull null
                    if (state == ActivityState.DONE && !pane.unread) null else state
                }
                .minByOrNull { it.priority } ?: if (working) ActivityState.WORKING else null
        val progress =
            panes.getOrNull(focusedPaneIndex)?.progress
                ?: panes.firstNotNullOfOrNull { it.progress }
        return HomeTabItem(
            windowId = windowId,
            title = title,
            directory = directory,
            panes = panes,
            focusedPaneIndex = focusedPaneIndex,
            primaryPaneId =
                panes.getOrNull(focusedPaneIndex)?.id ?: panes.firstOrNull()?.id.orEmpty(),
            working = working,
            attention = attention,
            unread = unread,
            progress = progress,
            activeInPanel = activeInPanel,
            cached = cached,
        )
    }

    private fun summarizeSession(
        session: SessionItem,
        tabs: List<HomeTabItem>,
        tabCount: Int,
        loaded: Boolean,
        cached: Boolean,
        sessionRecords: List<ActivityRecord>,
        seenKeys: Set<String>,
    ): HomeSessionItem {
        val hasAttention =
            tabs.any {
                it.attention == ActivityState.BLOCKED || it.attention == ActivityState.ERROR
            } ||
                sessionRecords.any {
                    it.state == ActivityState.BLOCKED || it.state == ActivityState.ERROR
                }
        val hasWorking =
            tabs.any { it.working } || sessionRecords.any { it.state == ActivityState.WORKING }
        val hasUnread =
            tabs.any { it.unread } || sessionRecords.any { it.notifiable && it.key !in seenKeys }
        return HomeSessionItem(
            session = session,
            tabs = tabs,
            tabCount = maxOf(tabCount, tabs.size),
            loaded = loaded,
            cached = cached,
            hasWorking = hasWorking,
            hasAttention = hasAttention,
            hasUnread = hasUnread,
        )
    }

    private fun topActivityRecord(
        records: List<ActivityRecord>,
        seenKeys: Set<String>,
    ): ActivityRecord? =
        records.minWithOrNull(
            compareBy<ActivityRecord> {
                    if (it.notifiable && it.key in seenKeys) it.state.priority + 5
                    else it.state.priority
                }
                .thenByDescending { it.timestamp },
        )
}
