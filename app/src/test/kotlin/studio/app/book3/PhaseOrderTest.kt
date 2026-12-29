package studio.app.book3

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhaseOrderTest {
    private val drawn = mutableListOf<String>()

    /** What a phase draws over the phone lies over all phases behind it in the list. */
    @Test
    fun theFirstPhaseStandsOutermostAndThePhoneIsDrawnOnce() {
        val phases = listOf(Frame("first"), Frame("second"))
        val phone = nested({ drawn += "phone" }, phases) { phase, inner -> (phase as Frame).Draw(inner) }
        ViewFrames().mount { view -> view.setContent { phone() } }
        assertEquals(listOf("first", "second", "phone"), drawn)
    }

    @Test
    fun withoutAPhaseThePhoneStandsAlone() {
        val phone = nested({ drawn += "phone" }, emptyList()) { _, inner -> inner() }
        ViewFrames().mount { view -> view.setContent { phone() } }
        assertEquals(listOf("phone"), drawn)
    }

    private inner class Frame(
        private val name: String,
    ) : PhaseWiring {
        @Composable
        fun Draw(inner: @Composable () -> Unit) {
            drawn += name
            inner()
        }
    }
}
