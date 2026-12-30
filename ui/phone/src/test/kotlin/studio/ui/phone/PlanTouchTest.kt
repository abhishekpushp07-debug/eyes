package studio.ui.phone

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.plan.PlanDrawing
import studio.ui.phone.plan.PlanPins
import studio.ui.phone.plan.PlanTouch
import studio.ui.phone.plan.pins

/** Who cannot see the plan goes from sign to sign by its name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlanTouchTest {
    private val floor = StoreRoom.place.floors.first()
    private val pins = StoreRoom.place.pins(floor.id)

    private fun ComposeView.actions(): List<CustomAccessibilityAction> =
        shellNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }

    private fun plan(
        touch: ((PlanTouch) -> Unit)?,
        check: (ComposeView) -> Unit,
    ) = withShell({
        StudioTheme { PlanDrawing(floor, Modifier.fillMaxSize(), PlanPins(pins), touch) }
    }) { view -> check(view) }

    @Test
    fun aReaderTouchesEverySignByItsName() {
        val touched = mutableListOf<PlanTouch>()
        plan(touched::add) { view ->
            assertEquals(pins.map { it.label }, view.actions().map { it.label })
            view.actions().forEach { it.action() }
            assertEquals(pins.map { PlanTouch(it.at, listOf(it.id)) }, touched)
        }
    }

    @Test
    fun aPlanThatIsOnlySeenOffersNothing() = plan(null) { assertEquals(emptyList<Any>(), it.actions()) }
}
