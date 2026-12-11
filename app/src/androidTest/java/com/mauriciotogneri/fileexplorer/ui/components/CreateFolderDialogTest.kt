package com.mauriciotogneri.fileexplorer.ui.components

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mauriciotogneri.fileexplorer.R
import com.mauriciotogneri.fileexplorer.ui.theme.FileExplorerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateFolderDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun createFolderDialog_displaysTitle() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val title = composeTestRule.activity.getString(R.string.action_create_folder)
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun createFolderDialog_emptyName_disablesCreate() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).assertIsNotEnabled()
    }

    @Test
    fun createFolderDialog_validName_enablesCreate() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("NewFolder")
        composeTestRule.waitForIdle()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).assertIsEnabled()
    }

    @Test
    fun createFolderDialog_invalidChars_showsError() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("invalid/name")
        composeTestRule.waitForIdle()

        val errorText = composeTestRule.activity.getString(R.string.error_invalid_name)
        composeTestRule.onNodeWithText(errorText).assertIsDisplayed()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).assertIsNotEnabled()
    }

    /**
     * "." and ".." hold no invalid character, so the invalid-characters message never covered them:
     * the button greyed out with nothing saying why. Both names are checked, since each is its own
     * comparison in the dialog.
     */
    @Test
    fun createFolderDialog_dotName_showsError() {
        assertCreateFolderRefusesReservedName(".")
    }

    @Test
    fun createFolderDialog_doubleDotName_showsError() {
        assertCreateFolderRefusesReservedName("..")
    }

    private fun assertCreateFolderRefusesReservedName(name: String) {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput(name)
        composeTestRule.waitForIdle()

        val errorText = composeTestRule.activity.getString(R.string.error_reserved_name)
        composeTestRule.onNodeWithText(errorText).assertIsDisplayed()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).assertIsNotEnabled()
    }

    @Test
    fun createFolderDialog_existingName_showsError() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = setOf("ExistingFolder"),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("ExistingFolder")
        composeTestRule.waitForIdle()

        val errorText = composeTestRule.activity.getString(R.string.error_name_exists)
        composeTestRule.onNodeWithText(errorText).assertIsDisplayed()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).assertIsNotEnabled()
    }

    @Test
    fun createFolderDialog_createButton_triggersCallback() {
        var createdName: String? = null

        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = { createdName = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("NewFolder")
        composeTestRule.waitForIdle()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).performClick()
        composeTestRule.waitForIdle()

        assertEquals("NewFolder", createdName)
    }

    @Test
    fun createFolderDialog_cancelButton_dismisses() {
        var dismissed = false

        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = { dismissed = true },
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val cancelText = composeTestRule.activity.getString(R.string.dialog_cancel)
        composeTestRule.onNodeWithText(cancelText).performClick()
        composeTestRule.waitForIdle()

        assertTrue(dismissed)
    }

    /**
     * Dialogs close only through their own buttons, so a stray tap cannot throw away a typed name.
     * The tap lands near the top of the screen, clear of the centred dialog and of the keyboard it
     * raises.
     */
    @Test
    fun createFolderDialog_tapOutside_staysOpen() {
        showDismissibleCreateFolderDialog()

        val metrics = composeTestRule.activity.resources.displayMetrics
        tapScreen(x = metrics.widthPixels / 2f, y = metrics.heightPixels / 10f)
        composeTestRule.waitForIdle()

        val title = composeTestRule.activity.getString(R.string.action_create_folder)
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
    }

    /**
     * Pressed twice: the dialog raises the keyboard, and the first press may only close it. Pressed
     * unconditionally, so that a dialog which does close lets the second press finish the activity
     * and the assertion below report it, rather than Espresso throwing first.
     */
    @Test
    fun createFolderDialog_back_staysOpen() {
        showDismissibleCreateFolderDialog()

        Espresso.pressBackUnconditionally()
        Espresso.pressBackUnconditionally()
        composeTestRule.waitForIdle()

        val title = composeTestRule.activity.getString(R.string.action_create_folder)
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
    }

    /** Shown the way screens show it: a dismiss request removes it. */
    private fun showDismissibleCreateFolderDialog() {
        composeTestRule.setContent {
            FileExplorerTheme {
                var showing by remember { mutableStateOf(true) }
                if (showing) {
                    CreateFolderDialog(
                        existingNames = emptySet(),
                        onDismiss = { showing = false },
                        onCreate = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun tapScreen(x: Float, y: Float) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val downTime = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            automation.injectInputEvent(event, true)
            event.recycle()
        }
    }

    @Test
    fun createFolderDialog_trailingSpaces_trimmed() {
        var createdName: String? = null

        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = { createdName = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("  FolderName  ")
        composeTestRule.waitForIdle()

        val createText = composeTestRule.activity.getString(R.string.dialog_create)
        composeTestRule.onNodeWithText(createText).performClick()
        composeTestRule.waitForIdle()

        assertEquals("FolderName", createdName)
    }

    @Test
    fun createFolderDialog_backslash_showsError() {
        composeTestRule.setContent {
            FileExplorerTheme {
                CreateFolderDialog(
                    existingNames = emptySet(),
                    onDismiss = {},
                    onCreate = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("").performTextInput("invalid\\name")
        composeTestRule.waitForIdle()

        val errorText = composeTestRule.activity.getString(R.string.error_invalid_name)
        composeTestRule.onNodeWithText(errorText).assertIsDisplayed()
    }
}
