package studio.ui.phone.outside

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.script.model.AppDef
import studio.script.model.Words
import studio.script.model.words.P53Words
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticeProgram
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.settleShell
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shellNodes
import studio.ui.phone.withShell
import studio.ui.testkit.audit.readAloud
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FIRST = 1
private const val MANY = 30
private const val NEXT = 31

/** More than one screen of an app from outside. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OutsideReadingTest {
    private val halt = AppDef(AppId("halt"), OUTSIDE, "Halt")
    private val rows = mutableStateOf((FIRST..MANY).map(::row).toPersistentList())

    private fun row(seq: Int) = AppLine(seq, "Line $seq.")

    /** He came for the newest line. What stood there before he came is not called out to him, and what comes now is. */
    @Test
    fun thePageOpensAtItsNewestLineAndSaysOnlyWhatComesWhileHeIsThere() {
        withShell({ StudioTheme(reduceMotion = true) { outsidePage(halt, rows.value) {} } }) { view ->
            fun called() =
                view
                    .shellNodes()
                    .filter { SemanticsProperties.LiveRegion in it.config }
                    .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                    .map { it.text }
            assertEquals("Line $MANY.", view.readAloud().last())
            assertEquals(emptyList(), called())
            rows.value = rows.value.adding(row(NEXT))
            view.settleShell()
            assertEquals("Line $NEXT.", view.readAloud().last())
            assertEquals(listOf("Line $NEXT."), called())
        }
    }

    /** On the lock a card also says what a press on it does. */
    @Test
    fun itsCardOnTheLockSaysThatItOpensTheApp() {
        val title = NoticeProgram(emptyList(), true).title
        val ticket = NoticeTarget.External(MANY.toLong(), AppNotice(halt.id, halt.label, "Your ticket"))
        var said = ""
        val lock =
            @Composable {
                val card = rememberNoticeTheme(PhoneTitle(title)) {}.lock.card
                said = card.description(Arrival(ticket.seq, ticket, halt.label, "Your ticket"))
            }
        withShell({ StudioTheme { lock() } }) {
            val opens = Words.of(title.manifest.locale).text(P53Words.OPENS_APP)
            assertEquals("Halt, Your ticket, $opens", said)
        }
    }
}
