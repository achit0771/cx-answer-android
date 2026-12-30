package com.cxanswer.ui

import android.text.method.PasswordTransformationMethod
import android.view.KeyEvent
import android.view.WindowManager
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.descendants
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CredentialInputTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun mainScreenStartsWithSecureWindow() {
        val window = compose.activity.window
        assertTrue(window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        assertTrue(window.decorView.isAttachedToWindow)
    }

    @Before fun openSettings() {
        compose.onNodeWithText("设置").performClick()
        compose.waitForIdle()
    }

    private fun field(label: String): CredentialEditText {
        val view = (compose.activity.window.decorView as ViewGroup).descendants
            .filterIsInstance<CredentialEditText>().single { it.hint == label }
        assertTrue(view.requestFocus())
        return view
    }

    private fun checkIme(label: String) {
        compose.runOnIdle {
            val edit = field(label)
            assertFalse(edit.isSaveEnabled)
            assertTrue(edit.transformationMethod is PasswordTransformationMethod)
            val ime = requireNotNull(edit.onCreateInputConnection(EditorInfo()))
            ime.commitText("abc", 1)
            assertEquals("abc", edit.text.toString())
            ime.deleteSurroundingText(3, 0)
            assertEquals(0, edit.length())
            repeat(8) {
                assertTrue(ime.deleteSurroundingText(1, 0))
                assertTrue(ime.deleteSurroundingTextInCodePoints(1, 0))
                assertTrue(ime.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)))
                assertTrue(ime.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL)))
            }
            assertTrue(ime.deleteSurroundingText(-1, 0))
            assertTrue(ime.deleteSurroundingTextInCodePoints(0, -1))
            assertTrue(edit.isFocused)
            ime.commitText("again", 1)
            ime.deleteSurroundingTextInCodePoints(1, 0)
            assertEquals("agai", edit.text.toString())
        }
        compose.onNodeWithText("本次启用在线查询").assertIsEnabled()
        compose.onNodeWithText("练习设置").assertExists()
        assertFalse(compose.activity.isFinishing)
    }

    @Test fun tokenImeDeletionAtEmptyBoundary() = checkIme("言溪题库 Token")

    @Test fun apiKeyImeDeletionAtEmptyBoundary() = checkIme("DeepSeek API Key")

    @Test fun selectAllThenHoldBackspaceAndTypeAgain() {
        compose.runOnIdle {
            val edit = field("言溪题库 Token")
            edit.setText("abc")
            edit.selectAll()
            repeat(12) { count ->
                assertTrue(edit.dispatchKeyEvent(KeyEvent(0, count.toLong(), KeyEvent.ACTION_DOWN,
                    KeyEvent.KEYCODE_DEL, count)))
                assertEquals(0, edit.length())
            }
            edit.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            assertTrue(edit.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_FORWARD_DEL)))
            assertTrue(edit.isFocused)
        }
        compose.onNodeWithText("本次启用在线查询").assertIsNotEnabled()
        compose.runOnIdle {
            val edit = field("言溪题库 Token")
            requireNotNull(edit.onCreateInputConnection(EditorInfo())).commitText("again", 1)
        }
        compose.onNodeWithText("本次启用在线查询").assertIsEnabled()
        assertFalse(compose.activity.isFinishing)
    }

    @Test fun clearButtonResetsBothEditorsAndSession() {
        compose.runOnIdle {
            field("言溪题库 Token").setText("example")
            field("DeepSeek API Key").setText("example")
        }
        compose.onNodeWithText("本次启用在线查询").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(AppSettings.session.value.online) }
        // Let the confirmation snackbar clear the bottom of the viewport before tapping.
        shadowOf(android.os.Looper.getMainLooper()).idleFor(6, TimeUnit.SECONDS)
        compose.mainClock.advanceTimeBy(6000)
        compose.onNodeWithText("清除凭据并离线").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertFalse(AppSettings.session.value.online)
            assertEquals(0, field("言溪题库 Token").length())
            assertEquals(0, field("DeepSeek API Key").length())
        }
    }
}
