package studio.ui.phone

import studio.kernel.Outcome
import studio.kernel.Registry
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SurfaceLayer
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.SurfaceResult
import studio.ui.phone.shell.renderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Explicit indices exercise both boundaries of a two-option interaction.
@Suppress("MagicNumber")
internal class SurfaceLayerTest {
    private var state = PhoneUiState<String>(locked = false)
    private val output = mutableListOf<SurfaceResult<String>>()

    @Test
    fun unknownKindFallsBackToRegisteredCard() {
        val registry = Registry.build<String, String> { register("card", "fallback") } as Outcome.Ok
        assertEquals("fallback", registry.value.renderer("other", "plain"))
    }

    @Test
    fun pinAndRestoreRetainRequestAndDispatchOnce() {
        val layer =
            SurfaceLayer<String, String>(
                SurfaceRequest("tool", "find", SurfaceStyle.Full, required = true, canPin = true),
                options = 2,
                active = { state.overlay },
                dispatch = { state = PhoneReducer.reduce(state, it) },
                respond = { output.add(it) },
            )
        layer.present()
        layer.dismiss()
        layer.pin(true)
        state = PhoneReducer.reduce(state, PhoneAction.Home)
        assertTrue(state.overlay?.pinned == true)
        assertNull(state.modal)
        layer.choose(0)
        assertTrue(output.isEmpty())
        layer.pin(false)
        assertEquals("tool", state.modal?.key)
        layer.choose(-1)
        layer.choose(1)
        layer.choose(0)
        assertEquals(listOf<SurfaceResult<String>>(SurfaceResult.Choose(1)), output)
        assertNull(state.overlay)
    }

    @Test
    fun replacingAnInteractionWithTheSameKeyRetiresItsOldCallbacks() {
        val first = surface()
        val current = surface()
        first.present()
        current.present()
        first.pin(true)
        assertTrue(state.modal != null)
        first.choose(1)
        first.dismiss()
        assertTrue(output.isEmpty())
        current.choose(0)
        assertEquals(listOf<SurfaceResult<String>>(SurfaceResult.Choose(0)), output)
    }

    @Test
    fun immediateRetryDoesNotInheritThePreviousCompletion() {
        val retry = surface()
        val first = surface { retry.present() }
        first.present()
        first.submit("attempt")
        assertEquals("tool", state.modal?.key)
        retry.pin(true)
        retry.pin(false)
        retry.submit("retry")
        assertEquals(
            listOf<SurfaceResult<String>>(SurfaceResult.Submit("attempt"), SurfaceResult.Submit("retry")),
            output,
        )
        assertNull(state.overlay)
    }

    private fun surface(onAnswer: () -> Unit = {}) =
        SurfaceLayer<String, String>(
            SurfaceRequest("tool", "find", SurfaceStyle.Full, required = false, canPin = true),
            options = 2,
            active = { state.overlay },
            dispatch = { state = PhoneReducer.reduce(state, it) },
            respond = {
                output.add(it)
                onAnswer()
                true
            },
        )
}
