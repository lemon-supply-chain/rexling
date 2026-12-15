package dev.lemon.rex

import android.content.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputContentInfo
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TerminalImageInputTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun imeEnterSubmitsPendingTextAndLeavesNewlineAndPasteAsText() {
        instrumentation.runOnMainSync {
            val sent = mutableListOf<String>()
            val view =
                TerminalView(instrumentation.targetContext).apply {
                    controlled = true
                    onInput = { sent += it }
                }
            view.onImeSubmit = {
                view.flushComposingText(restartIme = false)
                sent += "submit"
            }
            val input = view.onCreateInputConnection(EditorInfo())!!
            input.commitText("\n", 1)
            assertEquals(listOf("\n"), sent)

            view.imeEnterSubmits = true
            input.commitText("one\ntwo", 1)
            input.beginBatchEdit()
            input.setComposingText("prompt", 1)
            input.commitText("\n", 1)
            input.endBatchEdit()
            assertEquals(listOf("\n", "one\ntwo", "prompt", "submit"), sent)

            input.sendKeyEvent(
                android.view.KeyEvent(
                    0L,
                    0L,
                    android.view.KeyEvent.ACTION_DOWN,
                    android.view.KeyEvent.KEYCODE_ENTER,
                    0,
                    android.view.KeyEvent.META_SHIFT_ON,
                ),
            )
            assertEquals(TerminalInput.SHIFT_ENTER, sent.last())
            assertEquals(1, sent.count { it == "submit" })
        }
    }

    @Test
    fun keyboardAdvertisesImagesAndAcceptsThemWithoutSendingTextOrEnter() {
        instrumentation.runOnMainSync {
            var images = 0
            var text = ""
            var releases = 0
            var pasted = 0
            val view =
                TerminalView(instrumentation.targetContext).apply {
                    controlled = true
                    onInput = { text += it }
                    onImage = { uri, release ->
                        assertEquals(TestImageProvider.uri, uri)
                        images++
                        release()
                        true
                    }
                    onPaste = {
                        pasted++
                        true
                    }
                }
            val attrs = EditorInfo()
            val input = view.onCreateInputConnection(attrs)!!
            assertTrue(attrs.contentMimeTypes!!.contains("image/png"))
            assertTrue(
                input.commitContent(
                    InputContentInfo(
                        TestImageProvider.uri,
                        ClipDescription("image", arrayOf("image/png")),
                        null,
                    ),
                    0,
                    null,
                ),
            )
            assertEquals(1, images)
            assertEquals("", text)
            assertTrue(input.performContextMenuAction(android.R.id.paste))
            assertEquals(1, pasted)
            input.commitText("hello", 1)
            assertEquals("hello", text)
            view.onImage = { _, release ->
                releases++
                release()
                false
            }
            assertFalse(
                input.commitContent(
                    InputContentInfo(
                        TestImageProvider.uri,
                        ClipDescription("image", arrayOf("image/png")),
                        null,
                    ),
                    0,
                    null,
                ),
            )
            assertEquals(1, releases)
        }
    }

    @Test
    fun staleReadonlyAndNonImageCommitsCannotReachAnotherPane() {
        instrumentation.runOnMainSync {
            var images = 0
            var token = "pane-a"
            val view =
                TerminalView(instrumentation.targetContext).apply {
                    controlled = true
                    mouseTarget = { token }
                    onImage = { _, release ->
                        images++
                        release()
                        true
                    }
                    onPaste = {
                        images++
                        true
                    }
                }
            val input = view.onCreateInputConnection(EditorInfo())!!
            val image =
                InputContentInfo(
                    TestImageProvider.uri,
                    ClipDescription("image", arrayOf("image/png")),
                    null,
                )
            assertFalse(
                input.commitContent(
                    InputContentInfo(
                        TestImageProvider.uri,
                        ClipDescription("text", arrayOf("text/plain")),
                        null,
                    ),
                    0,
                    null,
                ),
            )
            token = "pane-b"
            assertFalse(input.commitContent(image, 0, null))
            assertFalse(input.performContextMenuAction(android.R.id.paste))
            token = "pane-a"
            view.controlled = false
            assertFalse(input.commitContent(image, 0, null))
            assertEquals(0, images)
        }
    }
}

@RunWith(AndroidJUnit4::class)
class ClipboardImagePasteTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun imageClipboardUsesUploadAndPlainTextKeepsOrdinaryPaste() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        ui.setContent { MaterialTheme { androidx.compose.material3.Text("Clipboard test") } }
        ui.runOnIdle {
            val old = clipboard.primaryClip
            try {
                var images = 0
                var text = ""
                clipboard.setPrimaryClip(
                    ClipData("Image", arrayOf("image/png"), ClipData.Item(TestImageProvider.uri)),
                )
                assertTrue(
                    pasteTerminalClipboard(
                        context,
                        {
                            assertEquals(TestImageProvider.uri, it)
                            images++
                            true
                        },
                        { text = it },
                    ),
                )
                assertEquals(1, images)
                assertEquals("", text)
                clipboard.setPrimaryClip(ClipData.newPlainText("Text", "hello\nworld"))
                assertTrue(
                    pasteTerminalClipboard(
                        context,
                        {
                            images++
                            true
                        },
                        { text = it },
                    ),
                )
                assertEquals(1, images)
                assertEquals("hello\nworld", text)
            } finally {
                if (old != null) clipboard.setPrimaryClip(old) else clipboard.clearPrimaryClip()
            }
        }
    }
}
