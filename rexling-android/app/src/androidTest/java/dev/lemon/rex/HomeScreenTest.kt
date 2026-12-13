package dev.lemon.rex

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chrisbanes.haze.HazeState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun homeRendersHostsSessionsTabsAndFiltersByEyeAndSearch() {
        var openedTab = ""
        var settingsOpened = false
        var activityDrawerOpened = false

        val hosts = sampleHomeHosts()

        ui.setContent {
            val haze = remember { HazeState() }
            RexTheme(false, ThemeCatalog.defaults[1]) {
                HomeScreen(
                    hosts = hosts,
                    attentionCount = 1,
                    networkAvailable = true,
                    networkConfigError = null,
                    hazeState = haze,
                    captureSheetBackdrop = false,
                    onConnectHost = {},
                    onDisconnectHost = {},
                    onRetryHost = {},
                    onAddHost = {},
                    onScanQr = {},
                    onEditHost = {},
                    onNewSession = {},
                    onRenameSession = {},
                    onCloseSession = {},
                    onOpenSession = { _, _ -> },
                    onOpenTab = { _, _, tab -> openedTab = tab.windowId },
                    onNewTab = { _, _ -> },
                    onOpenSettings = { settingsOpened = true },
                    onOpenActivityDrawer = { activityDrawerOpened = true },
                    onOpenNetwork = {},
                    onOpenPortForwards = {},
                )
            }
        }

        ui.onNodeWithText("Studio").assertIsDisplayed()
        ui.onNodeWithText(appString(R.string.home_tailnet_direct)).assertIsDisplayed()
        ui.onNodeWithText("claude").assertIsDisplayed()
        ui.onNodeWithText("nvim").assertIsDisplayed()

        // Tapping Eye filters to active/working tabs only.
        ui.onNodeWithTag("Home eye button").performClick()
        ui.onNodeWithText("claude").assertIsDisplayed()
        ui.onNodeWithText("nvim").assertDoesNotExist()

        // Long-pressing Eye opens the full Activity drawer.
        ui.onNodeWithTag("Home eye button").performTouchInput { longClick() }
        ui.runOnIdle { assertTrue(activityDrawerOpened) }

        // Toggle Eye off so all tabs return, then open Settings and tap a tab.
        ui.onNodeWithTag("Home eye button").performClick()
        ui.onNodeWithText("nvim").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals("win-2", openedTab) }

        ui.onNodeWithTag("Home settings button").performClick()
        ui.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun homeLandscapeMovesControlsIntoRightRail() {
        var settingsOpened = false
        val hosts = sampleHomeHosts()

        ui.setContent {
            val haze = remember { HazeState() }
            RexTheme(false, ThemeCatalog.defaults[1]) {
                Box(Modifier.size(840.dp, 400.dp)) {
                    HomeScreen(
                        hosts = hosts,
                        attentionCount = 1,
                        networkAvailable = true,
                        networkConfigError = null,
                        hazeState = haze,
                        captureSheetBackdrop = false,
                        onConnectHost = {},
                        onDisconnectHost = {},
                        onRetryHost = {},
                        onAddHost = {},
                        onScanQr = {},
                        onEditHost = {},
                        onNewSession = {},
                        onRenameSession = {},
                        onCloseSession = {},
                        onOpenSession = { _, _ -> },
                        onOpenTab = { _, _, _ -> },
                        onNewTab = { _, _ -> },
                        onOpenSettings = { settingsOpened = true },
                        onOpenActivityDrawer = {},
                        onOpenNetwork = {},
                        onOpenPortForwards = {},
                    )
                }
            }
        }

        ui.onNodeWithTag("Home landscape rail").assertIsDisplayed()
        ui.onNodeWithTag("Home bottom dock").assertDoesNotExist()

        val searchBounds = ui.onNodeWithTag("Home search button").getUnclippedBoundsInRoot()
        val filterBounds = ui.onNodeWithTag("Home filter button").getUnclippedBoundsInRoot()
        val eyeBounds = ui.onNodeWithTag("Home eye button").getUnclippedBoundsInRoot()
        val settingsBounds = ui.onNodeWithTag("Home settings button").getUnclippedBoundsInRoot()
        val listBounds = ui.onNodeWithTag("Home list").getUnclippedBoundsInRoot()

        val searchCenterX = (searchBounds.left + searchBounds.right) / 2
        val filterCenterX = (filterBounds.left + filterBounds.right) / 2
        val eyeCenterX = (eyeBounds.left + eyeBounds.right) / 2
        val settingsCenterX = (settingsBounds.left + settingsBounds.right) / 2

        assertTrue(kotlin.math.abs((searchCenterX - filterCenterX).value) <= 1f)
        assertTrue(kotlin.math.abs((searchCenterX - eyeCenterX).value) <= 1f)
        assertTrue(kotlin.math.abs((searchCenterX - settingsCenterX).value) <= 1f)

        assertTrue(listBounds.left <= 1.dp)
        assertTrue(listBounds.right - listBounds.left >= 750.dp)

        val claudeBounds = ui.onNodeWithText("claude").getUnclippedBoundsInRoot()
        val nvimBounds = ui.onNodeWithText("nvim").getUnclippedBoundsInRoot()
        assertTrue(claudeBounds.right <= nvimBounds.left + 2.dp)
        assertTrue(kotlin.math.abs((claudeBounds.top - nvimBounds.top).value) <= 2f)

        assertTrue(searchBounds.left >= listBounds.right - 1.dp)
        assertTrue(filterBounds.left >= listBounds.right - 1.dp)
        assertTrue(eyeBounds.left >= listBounds.right - 1.dp)
        assertTrue(settingsBounds.left >= listBounds.right - 1.dp)

        assertTrue(searchBounds.bottom <= filterBounds.top + 1.dp)
        assertTrue(filterBounds.bottom <= eyeBounds.top)
        assertTrue(eyeBounds.bottom <= settingsBounds.top)

        ui.onNodeWithTag("Home search button").performClick()
        ui.onNodeWithTag("Home landscape rail").assertIsDisplayed()
        ui.onNodeWithTag("Home search button").performClick()

        ui.onNodeWithTag("Home eye button").performClick()
        ui.onNodeWithText("claude").assertIsDisplayed()
        ui.onNodeWithText("nvim").assertDoesNotExist()

        ui.onNodeWithTag("Home settings button").performClick()
        ui.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun homeLandscapeDisplaysMultipleHostsInTwoColumns() {
        val linux =
            HomeHostItem(
                server =
                    ServerProfile("s2", "Linux", "https://linux.tail.ts.net", ServerIcon.SERVER),
                status = ServerStatus(phase = "connected"),
                connectionRequested = true,
                sessions = emptyList(),
            )
        val hosts = sampleHomeHosts() + linux

        ui.setContent {
            val haze = remember { HazeState() }
            RexTheme(false, ThemeCatalog.defaults[1]) {
                Box(Modifier.size(840.dp, 400.dp)) {
                    HomeScreen(
                        hosts = hosts,
                        attentionCount = 1,
                        networkAvailable = true,
                        networkConfigError = null,
                        hazeState = haze,
                        captureSheetBackdrop = false,
                        onConnectHost = {},
                        onDisconnectHost = {},
                        onRetryHost = {},
                        onAddHost = {},
                        onScanQr = {},
                        onEditHost = {},
                        onNewSession = {},
                        onRenameSession = {},
                        onCloseSession = {},
                        onOpenSession = { _, _ -> },
                        onOpenTab = { _, _, _ -> },
                        onNewTab = { _, _ -> },
                        onOpenSettings = {},
                        onOpenActivityDrawer = {},
                        onOpenNetwork = {},
                        onOpenPortForwards = {},
                    )
                }
            }
        }

        val studioBounds = ui.onNodeWithText("Studio").getUnclippedBoundsInRoot()
        val linuxBounds = ui.onNodeWithText("Linux").getUnclippedBoundsInRoot()
        assertTrue(studioBounds.right < linuxBounds.left)
        assertTrue(kotlin.math.abs((studioBounds.top - linuxBounds.top).value) <= 2f)
    }

    private fun sampleHomeHosts(): List<HomeHostItem> {
        val studio =
            ServerProfile("s1", "Studio", "https://studio.tail.ts.net", ServerIcon.MAC_STUDIO)
        return listOf(
            HomeHostItem(
                server = studio,
                status = ServerStatus(phase = "connected"),
                connectionRequested = true,
                tailnetRoute = TailnetRouteBadge.Direct,
                activeForwardCount = 2,
                sessions =
                    listOf(
                        HomeSessionItem(
                            session = SessionItem("sess-1", "rexling"),
                            hasWorking = true,
                            tabs =
                                listOf(
                                    HomeTabItem(
                                        windowId = "win-1",
                                        title = "claude",
                                        directory = "~/Dev/app/rexling",
                                        panes =
                                            listOf(
                                                HomePaneItem(
                                                    id = "p-1",
                                                    label = "claude",
                                                    program =
                                                        ProgramIdentity(
                                                            ProgramKind.CLAUDE,
                                                            "Claude Code",
                                                            "claude",
                                                        ),
                                                    title = "claude",
                                                    directory = "~/Dev/app/rexling",
                                                    working = true,
                                                    activity = ActivityState.WORKING,
                                                ),
                                            ),
                                        working = true,
                                        attention = ActivityState.WORKING,
                                    ),
                                    HomeTabItem(
                                        windowId = "win-2",
                                        title = "nvim",
                                        directory = "~/Dev/app/docs",
                                        panes =
                                            listOf(
                                                HomePaneItem(
                                                    id = "p-2",
                                                    label = "nvim",
                                                    program =
                                                        ProgramIdentity(
                                                            ProgramKind.NEOVIM,
                                                            "Neovim",
                                                            "nvim",
                                                        ),
                                                    title = "nvim",
                                                    directory = "~/Dev/app/docs",
                                                ),
                                            ),
                                    ),
                                ),
                        ),
                    ),
            ),
        )
    }

    @Test
    fun preferencesSearchFindsNestedSettingsDirectlyFromRoot() {
        var enterSubmits by mutableStateOf(false)
        ui.setContent {
            RexTheme(false, ThemeCatalog.defaults[1]) {
                PreferencesSheet(
                    onAppearance = {},
                    onFont = {},
                    onAlerts = {},
                    onAbout = {},
                    onClose = {},
                    enterSubmits = enterSubmits,
                    onEnterSubmits = { enterSubmits = it },
                )
            }
        }

        ui.onNodeWithTag("Preferences search field").performClick()
        ui.onNodeWithTag("Preferences search field").performTextInput("Enter")
        val row = ui.onNode(hasText(appString(R.string.keyboard_enter_sends)) and isToggleable())
        row.assertIsDisplayed().assertIsOff().performClick().assertIsOn()
        ui.runOnIdle { assertTrue(enterSubmits) }
    }
}
