package studio.surfaces

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.ledger.LedgerPlugin
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Target
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.cross.BoardEditor
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.argumentBoard
import studio.surfaces.cross.identified
import studio.surfaces.search.Handle
import studio.surfaces.search.SearchFeedback
import studio.surfaces.search.TimeControls
import studio.surfaces.search.TimeSearch
import studio.surfaces.search.TimeStrip
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals

/** A page with a way back on it: the back of the phone goes the same way, one page at a time, and never out of the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LeadsBackTest {
    private val lex = Lexicons.defaults
    private val back = lex.text(LexKeys.CHAT_BACK)

    @Test
    fun fromTheEvidenceToTheBoard() {
        val rows = listOf(Target.Pin(PinId("P01")) to "Warm receipt").identified().toPersistentList()
        val board = BoardEditor(CrossState<ClaimId, Target>(emptyList(), setOf(SLOTS)))
        pages({ argumentBoard("Order", persistentMapOf(), board, rows) {} }) {
            nodes().first { it.clickable && lex.text(LexKeys.EVIDENCE_ATTACH) in it.label }.activate()
        }
    }

    @Test
    fun fromTheListOfPapersToTheTwoPapers() =
        pages({ pickSample(filled = false) }) { pick(lex.text(LexKeys.COMPARE_CHOOSE)) }

    @Test
    fun fromTheAnswersInWordsToThePictures() =
        ToolSession({ comparisonFixture(it, "Look elsewhere.") }).use { phone ->
            val host = SpokenTarget()
            val controls = SearchFeedback(phone.session).choices
            val plugin = ComparePlugin(phone.session, host, controls) { remember(it) { ImageBitmap(SIDE, SIDE) } }
            val request = SurfaceRequest(plugin.kind, checkNotNull(phone.state.interaction))
            pages({ plugin.Surface(request, host) }) {
                repeat(MISSES) {
                    custom(lex.text(LexKeys.COMPARE_ELSEWHERE))
                    pick(lex.text(LexKeys.DECISION_CONFIRM))
                    phone.settle()
                }
                pick(lex.text(LexKeys.DECISION_SHOW_OPTIONS))
            }
        }

    @Test
    fun fromTheMinuteToTheWholeDay() {
        val day = StoryDate(YEAR, DAY, DAY)
        val controls = TimeControls(setOf(day), { _, _ -> FIRST }, { error("He has chosen nothing") }, { it.name }) { "" }
        pages({ TimeStrip(TimeSearch(day), controls) }) {
            nodes().first { it.clickable && Handle.START.name in it.label }.activate()
        }
    }

    /** While he writes today's page he looks up an old one: two steps lead back to his pen. */
    @Test
    fun fromAnOldPageToTheOneHeWrites() =
        ToolSession(::twoDays).use { phone ->
            val context = (phone.pack.ops.first() as Op.Enter).context as OpContext.InApp
            phone.session.intent(Intent.Focus(context))
            phone.settle()
            val blanks = phone.pack.pages.first().lines.flatten().count { it is PagePart.Blank }
            phone.play(Input.Fill(FIRST, List(blanks) { FIRST }))
            SessionPhoneHost(phone.session, phone.title, NoSheet, Unit) {}.use { host ->
                val ledger = checkNotNull(LedgerPlugin.attach(phone.session, host))
                pages({ ledger.Screen(AppRoute(context.id), host) }, steps = 2) {
                    pick(lex.text(LexKeys.NOTEBOOK_PAGES))
                    nodes().last { it.clickable }.activate()
                }
            }
        }

    /** [open] leads him [steps] pages deep. Each back takes one away, and only the next one is for the phone. */
    private fun pages(
        content: @Composable () -> Unit,
        steps: Int = 1,
        open: SpokenScreen.() -> Unit,
    ) {
        var left = 0
        val ways = { screen: SpokenScreen -> screen.nodes().count { it.clickable && it.label == back } }
        spokenScreen({
            BackHandler { left++ }
            content()
        }) {
            open()
            for (deep in steps downTo 1) {
                assertEquals(deep, ways(this))
                back()
                assertEquals(0, left, "The phone went away from page $deep")
            }
            assertEquals(0, ways(this))
            back()
            assertEquals(1, left)
        }
    }

    private fun twoDays(source: EpisodePack): EpisodePack {
        val place = source.ops.takeWhile { it !is Op.Page }.last { it is Op.Enter }
        val day = source.pages.first()
        val ops = listOf(place, Op.Page(FIRST), Op.Page(NEXT), Op.Lock("End", true))
        return EpisodePack(source.header, ops, source.interactions, listOf(day, day)).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val NEXT = 1
        const val SLOTS = 2
        const val MISSES = 3
        const val SIDE = 90
        const val YEAR = 2025
        const val DAY = 2
    }
}
