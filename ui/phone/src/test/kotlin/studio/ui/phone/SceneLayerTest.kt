package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class SceneLayerTest {
    @Test
    fun returningToThePhoneRetainsTheExactStack() {
        val phone = PhoneUiState<String>(locked = false)
        val app = PhoneReducer.reduce(phone, PhoneAction.OpenApp(AppId("notes"), "entry"))
        val scene = PhoneReducer.reduce(app, PhoneAction.EnterScene(PlaceId("outside")))
        assertNull(scene.overlay)
        assertSame(scene, PhoneReducer.reduce(scene, PhoneAction.Back))
        val after = PhoneReducer.reduce(scene, PhoneAction.LeaveScene)
        assertSame(app.stack, after.stack)
        assertEquals(app, after)
    }
}
