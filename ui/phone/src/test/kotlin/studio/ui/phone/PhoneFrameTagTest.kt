package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.AppDef
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneFrameTag.Screen
import studio.ui.phone.shell.PhoneFrameTag.Surface
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.frameTag
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PhoneFrameTagTest {
    private val home = PhoneUiState<AppRoute>(locked = false)
    private val id = AppId("private-id")
    private val installed = listOf(AppDef(id, "files", "Private title"))
    private val app = PhoneReducer.reduce(home, PhoneAction.OpenApp(id, AppRoute(id, ThreadId("private-thread"))))

    @Test
    fun onlyKnownKindsAndDisplayCategoriesCanEnterTheFrameHistory() {
        assertEquals(PhoneFrameTag(Screen.HOME, null), home.tag())
        assertEquals(PhoneFrameTag(Screen.FILES, null), app.tag())
        assertEquals(PhoneFrameTag(Screen.LOCK, null), app.copy(locked = true).tag())
        assertEquals(PhoneFrameTag(Screen.SCENE, null), app.copy(scene = PlaceId("private-place")).tag())
        for (unknown in listOf("lock", "private-kind", "scene")) {
            val custom = listOf(AppDef(id, unknown, "Private label"))
            assertEquals(PhoneFrameTag(Screen.APP, null), app.frameTag(custom, false, false, false))
        }
    }

    @Test
    fun openingAThreadChangesTheScreenWithoutIdentifyingTheConversation() {
        val chat = listOf(AppDef(id, "chat", "Private label"))
        val list = PhoneReducer.reduce(home, PhoneAction.OpenApp(id, AppRoute(id)))
        assertEquals(Screen.CHAT_LIST, list.frameTag(chat, false, false, false).screen)
        assertEquals(PhoneFrameTag(Screen.CHAT, null), app.frameTag(chat, false, false, false))
    }

    @Test
    fun overlaysAndShadeKeepTheObscuredAppAndNeverExposeTheirKeys() {
        val overlay = Overlay("private-key", required = false, coversContext = false)
        val dialog = app.copy(overlay = overlay)
        assertEquals(PhoneFrameTag(Screen.FILES, Surface.DIALOG), dialog.tag())
        assertEquals(Surface.SHEET, dialog.frameTag(installed, false, true, true).surface)
        assertEquals(Surface.SHADE, dialog.frameTag(installed, true, true, true).surface)
        assertEquals(Surface.FULL, app.copy(overlay = overlay.copy(coversContext = true)).tag().surface)
        assertEquals(Surface.QUESTION, app.copy(overlay = overlay.copy(pinned = true)).tag().surface)
        assertEquals(Surface.QUESTION, app.frameTag(installed, false, false, true).surface)
    }

    private fun PhoneUiState<AppRoute>.tag() = frameTag(installed, false, false, false)
}
