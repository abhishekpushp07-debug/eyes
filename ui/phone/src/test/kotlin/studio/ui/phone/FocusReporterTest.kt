package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.ui.phone.shell.FocusReporter
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import kotlin.test.Test
import kotlin.test.assertEquals

// Fractions bracket the visibility threshold.
@Suppress("MagicNumber")
internal class FocusReporterTest {
    @Test
    fun modalAndLifecycleChangesDoNotDuplicateFocus() {
        val emissions = mutableListOf<String?>()
        val reporter = FocusReporter<String, String>({ _, page -> page }, { it.value }) { emissions.add(it) }
        val home = PhoneUiState<String>(locked = false)
        val app = PhoneReducer.reduce(home, PhoneAction.OpenApp(AppId("inbox"), "thread"))
        val sheet = Overlay("prompt", required = true, coversContext = true)
        reporter.observe(home, true)
        reporter.observe(app, true, 0.49f)
        reporter.observe(app, true, 0.5f)
        reporter.observe(app, true)
        reporter.observe(app.copy(overlay = sheet), true)
        reporter.observe(app.copy(overlay = sheet.copy(pinned = true)), true)
        reporter.observe(home, true)
        reporter.observe(home, false)
        assertEquals(listOf(null, "thread", null, "thread", null), emissions)
        reporter.observe(app.copy(scene = PlaceId("park")), true)
        reporter.observe(app, false)
        reporter.observe(app.copy(locked = true), true)
        reporter.observe(null, true)
        assertEquals(listOf("park", null), emissions.takeLast(2))
    }
}
