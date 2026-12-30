package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.words.P67Words
import kotlin.test.assertTrue

/** The line of a night on a phone that is ended, and with the largest letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-xhdpi")
internal class P67NightPhoneTest {
    /** He swipes the app away. The next process has only what the last one has written down. */
    @Test
    fun whatHeLaidOutIsThereInTheNextProcess() {
        val disk = EveningDisk()
        EveningPhone("en", QUIET, disk = disk).use { phone ->
            phone.until(SILENCE)
            phone.keepRows()
            phone.layOut()
            phone.touch(phone.words.text(P67Words.CLOCK_TURN))
            phone.touch(NINETEEN)
            phone.layDown()
        }
        EveningPhone("en", QUIET, disk = disk).use { phone ->
            phone.takeUp()
            phone.openTheLine()
            assertTrue(phone.said().any { TURNED in it } && phone.said().any { NINETEEN in it }, "${phone.said()}")
            phone.save("again")
            phone.touch(phone.words.text(P67Words.SHOW_THIS))
            assertTrue(phone.state.interaction?.index != SILENCE, "${phone.said()}")
        }
    }

    @Test
    fun theNightAsAList() = inspect(Page("night-list", PLACE, P67Words.AS_LINE, P67Words.SHOW_THIS) { hold() })

    @Test
    fun theNightOnItsLine() =
        inspect(
            Page("night-line", PLACE, P67Words.AS_LIST, P67Words.SHOW_THIS) {
                hold()
                touch(words.text(P67Words.AS_LINE))
            },
        )

    private fun EveningPhone.hold() {
        keepRows()
        layOut()
        touch(words.text(P67Words.CLOCK_TURN))
        touch("20:24", "20:43")
    }

    private fun EveningPhone.keepRows() {
        // His question lies over every page until he puts it aside.
        if (said().any { words.text(P67Words.LAY_OUT) in it }) leave()
        for ((paper, row) in listOf("Loan ledger" to "20:24", "Gate register" to "20:31")) {
            listOf("Home", "Files", paper, row, words.text(P67Words.KEEP)).forEach { touch(it) }
        }
    }

    private fun EveningPhone.layOut() {
        openTheLine()
        touch(words.text(P67Words.AS_LIST))
    }

    /** The bar opens first, and then it shows the tool. */
    private fun EveningPhone.openTheLine() {
        val asked = checkNotNull(state.interaction).prompt
        val layOut = words.text(P67Words.LAY_OUT)
        // In a new process it stands open already.
        if (said().none { layOut in it }) {
            if (said().none { asked in it }) touch("Mrs Rao")
            touch(asked)
        }
        touch(layOut)
    }

    private fun EveningPhone.touch(vararg words: String) {
        fun way() =
            nodes().lastOrNull { node -> words.all { it in node.said() } && SemanticsActions.OnClick in node.config }
        repeat(PAGES) { if (way() == null) further() }
        val node = way()
        check(
            checkNotNull(
                node,
            ) { "No \"${words.toList()}\" in ${said()}" }.config[SemanticsActions.OnClick].action?.invoke() ==
                true,
        )
        settle()
    }

    /** With the largest letters it lies under the fold. */
    private fun EveningPhone.further() {
        val page = nodes().lastOrNull { SemanticsActions.ScrollBy in it.config }
        check(
            page
                ?.config
                ?.get(SemanticsActions.ScrollBy)
                ?.action
                ?.invoke(HERE, PART) != false,
        )
        settle()
    }

    private companion object {
        const val PAGES = 8
        const val HERE = 0f
        const val PART = 200f
        val QUIET = Evening("p67", reports = "phase-67")
        const val SILENCE = 5
        val PLACE = Place(SILENCE, "mrs-rao", "chat", QUIET)
        const val TURNED = "Gate register, 7 minutes fast, now set right"
        const val NINETEEN = "Nothing from 20:24 to 20:43, 19 minutes"
    }
}
