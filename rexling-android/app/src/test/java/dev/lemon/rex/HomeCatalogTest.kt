package dev.lemon.rex

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class HomeCatalogTest {
    private val serverA =
        ServerProfile("srv-a", "Studio", "https://studio.tail123.ts.net", ServerIcon.MAC_STUDIO)
    private val serverB =
        ServerProfile("srv-b", "Build Box", "http://192.168.1.20:7297", ServerIcon.SERVER)

    @Test
    fun buildsLiveSelectedSessionAndBackgroundCatalogSessionsTogether() {
        val cache = HomeTopologyCache()
        val catalogSnapshot =
            PaneCatalogSnapshot(
                windows =
                    listOf(
                        PaneCatalogWindow("sess-bg", "win-bg-1", "Window", index = 0),
                        PaneCatalogWindow("sess-bg", "win-bg-2", "Logs", index = 1),
                    ),
                items =
                    listOf(
                        PaneCatalogEntry(
                            session = "sess-bg",
                            block = "blk-bg-1",
                            label = "Terminal",
                            program = ProgramIdentity(ProgramKind.NEOVIM, "Neovim", "nvim"),
                            title = "MainActivity.kt",
                            directory = "~/Dev/app/rexling",
                            window = "win-bg-1",
                            windowLabel = "Window",
                            windowIndex = 0,
                        ),
                        PaneCatalogEntry(
                            session = "sess-bg",
                            block = "blk-bg-2",
                            label = "Terminal",
                            program = ProgramIdentity.Terminal,
                            title = "tail -f",
                            directory = "/var/log",
                            window = "win-bg-2",
                            windowLabel = "Logs",
                            windowIndex = 1,
                        ),
                    ),
                partial = false,
                error = false,
            )

        val activeWindow =
            WindowItem(
                id = "win-live-1",
                label = "Window",
                blocks = listOf(BlockItem("blk-1", "Terminal"), BlockItem("blk-2", "Terminal")),
            )
        val liveState =
            AppState(
                phase = "connected",
                selectedSession = "sess-live",
                selectedBlock = "blk-1",
                sessions =
                    listOf(
                        SessionItem("sess-live", "rexling"),
                        SessionItem("sess-bg", "ops"),
                    ),
                windows = listOf(activeWindow),
                programs =
                    mapOf(
                        "blk-1" to ProgramIdentity(ProgramKind.CODEX, "Codex", "codex"),
                        "blk-2" to ProgramIdentity(ProgramKind.GIT, "Git", "lazygit"),
                    ),
                titles = mapOf("blk-1" to "Refactor Home UI"),
                directories = mapOf("blk-1" to "~/Dev/app/rexling"),
                workingBlocks = setOf("blk-1"),
                paneCatalog = catalogSnapshot,
            )

        val hosts =
            HomeCatalog.build(
                listOf(
                    HomeCatalog.ServerSnapshot(
                        server = serverA,
                        status = ServerStatus(phase = "connected"),
                        connectionRequested = true,
                        state = liveState,
                        orderedWindows = liveState.windows,
                        isActiveServer = true,
                    ),
                ),
                cache = cache,
            )

        assertEquals(1, hosts.size)
        val host = hosts.single()
        assertEquals(2, host.sessions.size)

        val liveSession = host.sessions[0]
        assertEquals("rexling", liveSession.session.label)
        assertTrue(liveSession.hasWorking)
        assertEquals(1, liveSession.tabs.size)
        val liveTab = liveSession.tabs.single()
        assertEquals("Refactor Home UI", liveTab.title)
        assertEquals("~/Dev/app/rexling", liveTab.directory)
        assertEquals(2, liveTab.panes.size)
        assertTrue(liveTab.working)
        assertTrue(liveTab.activeInPanel)

        val bgSession = host.sessions[1]
        assertEquals("ops", bgSession.session.label)
        assertEquals(2, bgSession.tabs.size)
        assertEquals("MainActivity.kt", bgSession.tabs[0].title)
        assertEquals("~/Dev/app/rexling", bgSession.tabs[0].directory)
        assertEquals("Logs", bgSession.tabs[1].title)

        // When the server later disconnects, cached presentation remains browsable offline
        // without retaining live working or activeInPanel state.
        val offlineHosts =
            HomeCatalog.build(
                listOf(
                    HomeCatalog.ServerSnapshot(
                        server = serverA,
                        status = ServerStatus(phase = "disconnected"),
                        connectionRequested = false,
                        state = AppState(phase = "disconnected"),
                        orderedWindows = emptyList(),
                        isActiveServer = true,
                    ),
                ),
                cache = cache,
            )
        val offlineSession = offlineHosts.single().sessions.first()
        assertTrue(offlineSession.cached)
        assertFalse(offlineSession.hasWorking)
        assertFalse(offlineSession.tabs.first().working)
        assertFalse(offlineSession.tabs.first().activeInPanel)
        assertEquals("Refactor Home UI", offlineSession.tabs.first().title)
    }

    @Test
    fun omnisearchEyeAndHostFilterComposeCleanly() {
        val tabIdle =
            HomeTabItem(
                windowId = "w1",
                title = "nvim",
                directory = "~/Dev/api-gateway",
                panes =
                    listOf(
                        HomePaneItem(
                            id = "p1",
                            label = "nvim",
                            program = ProgramIdentity(ProgramKind.NEOVIM, "Neovim", "nvim"),
                            title = "",
                            directory = "~/Dev/api-gateway",
                        ),
                    ),
            )
        val tabBlocked =
            HomeTabItem(
                windowId = "w2",
                title = "Approve migration",
                directory = "~/Dev/billing",
                panes =
                    listOf(
                        HomePaneItem(
                            id = "p2",
                            label = "claude",
                            program = ProgramIdentity(ProgramKind.CLAUDE, "Claude Code", "claude"),
                            title = "Approve migration",
                            directory = "~/Dev/billing",
                            activity = ActivityState.BLOCKED,
                            unread = true,
                        ),
                    ),
                attention = ActivityState.BLOCKED,
                unread = true,
            )
        val onlineHost =
            HomeHostItem(
                server = serverA,
                status = ServerStatus(phase = "connected"),
                connectionRequested = true,
                sessions =
                    listOf(
                        HomeSessionItem(
                            session = SessionItem("s1", "backend"),
                            tabs = listOf(tabIdle, tabBlocked),
                            hasAttention = true,
                            hasUnread = true,
                        ),
                    ),
            )
        val offlineHost =
            HomeHostItem(
                server = serverB,
                status = ServerStatus(phase = "disconnected"),
                connectionRequested = false,
                sessions = emptyList(),
            )
        val all = listOf(onlineHost, offlineHost)

        // Eye filter keeps only active/blocked/unread tabs and drops idle tabs & offline hosts.
        val activeFiltered =
            HomeCatalog.filter(all, query = "", activeOnly = true, hostFilter = HostFilter())
        assertEquals(1, activeFiltered.size)
        assertEquals(
            listOf("w2"),
            activeFiltered.single().sessions.single().tabs.map { it.windowId },
        )

        // Omnisearch matches working directory path segments and program names.
        val pathFiltered =
            HomeCatalog.filter(
                all,
                query = "api-gateway",
                activeOnly = false,
                hostFilter = HostFilter(),
            )
        assertEquals(1, pathFiltered.size)
        assertEquals(listOf("w1"), pathFiltered.single().sessions.single().tabs.map { it.windowId })

        // HostFilter ONLINE hides disconnected hosts even with an empty query.
        val onlineOnly =
            HomeCatalog.filter(
                all,
                query = "",
                activeOnly = false,
                hostFilter = HostFilter(mode = HostFilterMode.ONLINE),
            )
        assertEquals(listOf("srv-a"), onlineOnly.map { it.server.id })

        // HostFilter SELECTED toggles specific host IDs.
        val toggled = HostFilter().toggle("srv-a", listOf("srv-a", "srv-b"))
        assertEquals(HostFilterMode.SELECTED, toggled.mode)
        assertFalse(toggled.isSelected("srv-a"))
        assertTrue(toggled.isSelected("srv-b"))
    }

    @Test
    fun resolvesTailscaleRouteFromPeerState() {
        val status =
            JSONObject()
                .put("BackendState", "Running")
                .put(
                    "Peer",
                    JSONObject()
                        .put(
                            "nodekey:1",
                            JSONObject()
                                .put("HostName", "studio")
                                .put("DNSName", "studio.tail123.ts.net.")
                                .put("Online", true)
                                .put("Active", true)
                                .put("CurAddr", "192.168.1.50:41641")
                                .put("Relay", "tok"),
                        )
                        .put(
                            "nodekey:2",
                            JSONObject()
                                .put("HostName", "cloud")
                                .put("DNSName", "cloud.tail123.ts.net.")
                                .put("TailscaleIPs", JSONArray().put("100.90.1.2"))
                                .put("Online", true)
                                .put("Active", true)
                                .put("CurAddr", "")
                                .put("Relay", "hkg"),
                        ),
                )

        assertEquals(
            TailnetRouteBadge.Direct,
            HomeCatalog.resolveTailnetRoute(
                "https://studio.tail123.ts.net",
                ServerNetworkRoute.BUILTIN,
                status,
            ),
        )
        assertEquals(
            TailnetRouteBadge.Derp("HKG"),
            HomeCatalog.resolveTailnetRoute(
                "ssh://lemon@100.90.1.2",
                ServerNetworkRoute.BUILTIN,
                status,
            ),
        )
        assertNull(
            HomeCatalog.resolveTailnetRoute(
                "https://studio.tail123.ts.net",
                ServerNetworkRoute.PHONE,
                status,
            ),
        )
    }

    @Test
    fun compactPathPreservesProjectFolderAtTail() {
        assertEquals("~/Dev/rexling", compactHomePath("~/Dev/rexling", maxChars = 24))
        assertEquals(
            "~/…/app/rexling",
            compactHomePath("~/Documents/workspace/projects/app/rexling", maxChars = 24),
        )
    }
}
