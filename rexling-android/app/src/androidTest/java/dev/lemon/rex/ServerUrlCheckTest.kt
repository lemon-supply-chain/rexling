package dev.lemon.rex

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicReference
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

class ServerUrlCheckTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun anUnverifiedSshHostShowsVerificationWithoutAReachabilityClaim() {
        val profile = ServerProfile.create("Unknown SSH host", "ssh://tester@127.0.0.1:1")
        ui.setContent { MaterialTheme { ServerEditor(profile, {}) { _, _, _ -> null } } }
        val message = appString(R.string.server_check_verify_ssh_fingerprint)
        ui.waitUntil(8_000) { ui.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(message).assertIsDisplayed()
        ui.onNodeWithText("Can’t reach server", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Reachable", substring = true).assertDoesNotExist()
    }

    @SdkSuppress(minSdkVersion = 37)
    @Test
    fun aLanDraftRequestsPermissionBeforeSavingAndExplainsDenial() {
        assumeFalse(
            LocalNetworkPermission.available(
                InstrumentationRegistry.getInstrumentation().targetContext,
            ),
        )
        val profile = ServerProfile.create("LAN SSH host", "ssh://tester@rexling-test.local")
        var requests = 0
        var saves = 0
        ui.setContent {
            MaterialTheme {
                ServerEditor(
                    profile,
                    {},
                    requestLocalNetwork = { _, denied ->
                        requests++
                        denied()
                    },
                ) { _, _, _ ->
                    saves++
                    null
                }
            }
        }
        val message = appString(R.string.server_check_local_network_needed)
        ui.waitUntil(8_000) { ui.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(appString(R.string.allow_local_network_access)).assertIsDisplayed()
        ui.onNodeWithText(appString(R.string.save), substring = false).performClick()
        val denied = appString(R.string.allow_local_network_to_connect_period)
        ui.waitUntil(8_000) { ui.onAllNodesWithText(denied).fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle {
            assertEquals(1, requests)
            assertEquals(0, saves)
        }
    }

    @Test
    fun addServerChecksTheDraftWithoutSavingIt() {
        val hello = AtomicReference<WebSocket>()
        val requestedVersion = AtomicReference<Pair<WebSocket, String>>()
        MockWebServer().use { rex ->
            rex.enqueue(
                MockResponse()
                    .addHeader("Sec-WebSocket-Protocol", "rex.control.v1")
                    .withWebSocketUpgrade(
                        object : WebSocketListener() {
                            override fun onOpen(webSocket: WebSocket, response: Response) {
                                hello.set(webSocket)
                            }

                            override fun onMessage(webSocket: WebSocket, text: String) {
                                val request = JSONObject(text)
                                if (request.optString("type") == "hello") {
                                    webSocket.send(
                                        """{"type":"welcome","protocol":"rex.control.v1","api_revision":9,"limits":{"max_message_bytes":1048576},"client":{"id":"client:test"}}""",
                                    )
                                } else if (request.optString("method") == "server.version") {
                                    requestedVersion.set(webSocket to request.getString("id"))
                                }
                            }
                        },
                    ),
            )
            rex.start(InetAddress.getByName("127.0.0.1"), 0)
            var saves = 0
            ui.setContent {
                MaterialTheme {
                    ServerEditor(null, {}) { _, _, _ ->
                        saves++
                        null
                    }
                }
            }
            ui.onNodeWithText(appString(R.string.server_url_supporting_text)).assertIsDisplayed()
            val url = "http://127.0.0.1:${rex.port}"
            ui.onNodeWithText(appString(R.string.server_url)).performTextInput(url)
            ui.waitUntil(8_000) { requestedVersion.get() != null }
            ui.onNodeWithText(appString(R.string.checking)).assertIsDisplayed()
            val (ws, id) = requestedVersion.get()
            ws.send(
                """{"type":"response","id":"$id","payload":{"rex_version":"0.1.0-preview.25"}}""",
            )
            val reachable =
                "${appString(R.string.reachable)} · ${appString(R.string.rex_version_format, "0.1.0-preview.25")}"
            ui.waitUntil(8_000) {
                ui.onAllNodesWithText(reachable).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText(reachable).assertIsDisplayed()
            ui.onNodeWithText(url).performTextReplacement("http://127.0.0.1:1")
            ui.onNodeWithText(reachable).assertDoesNotExist()
            val cantReachPrefix = appString(R.string.cant_reach_server_format, "").trimEnd()
            ui.waitUntil(8_000) {
                ui.onAllNodesWithText(cantReachPrefix, substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            ui.onNodeWithText(cantReachPrefix, substring = true).assertIsDisplayed()
            ui.runOnIdle { assertEquals(0, saves) }
            hello.get()?.close(1000, null)
        }
    }
}
