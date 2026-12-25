package studio.surfaces.search

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.submitAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.SeasonId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.surfaces.tool.ToolFeedback
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class TypedSearchOptionsTest : ConversationFixture() {
    @Test
    fun twoLocalTextMissesAllowOneRealAnswerAndNoShadowedOption() {
        val answer = Target.Text("receipt")
        val policy = buildJsonObject { put("missLimit", LIMIT) }
        search(listOf(answer, answer), policy).use { time ->
            val session = time.director
            val frame = session.state.value
            val feedback = SearchFeedback(session).choices
            repeat(LIMIT) {
                assertTrue(feedback.options(frame).isEmpty())
                val input = Input.Submit(INDEX, Target.Text("ticket"))
                assertTrue(session.submitAnswer(frame, input, feedback::missed))
                time.advanceUntilIdle()
                assertSame(frame, session.state.value)
            }
            time.confirm(feedback)
        }
    }

    @Test
    fun delayedAppAnswerReceivesOneAcceptanceAndSkipsTheAbsentApp() {
        val policy = buildJsonObject { put("optionDelayMs", WAIT_MS) }
        val targets = listOf(Target.App(AppId("chat")), Target.App(AppId("missing")))
        search(targets, policy).use { time ->
            val frame = time.director.state.value
            val feedback = SearchFeedback(time.director).choices
            feedback.elapsed(frame, WAIT_MS.dec())
            assertTrue(feedback.options(frame).isEmpty())
            feedback.elapsed(frame, WAIT_MS)
            time.confirm(feedback)
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.confirm(feedback: ToolFeedback) {
        val frame = director.state.value
        val offered = feedback.options(frame).single()
        assertEquals(INDEX, offered.index)
        assertFalse(feedback.confirm(frame, offered.copy()) { error("Forged option") })
        assertFalse(feedback.confirm(frame.copy(), offered) { error("Old frame") })
        val receipts = mutableListOf<Boolean>()
        assertTrue(feedback.confirm(frame, offered, receipts::add))
        advanceUntilIdle()
        assertTrue(receipts.single())
        assertTrue(director.state.value.view.ended)
        assertTrue(director.state.value.lastRejection == null)
        assertFalse(feedback.confirm(frame, offered) { error("Retired row") })
    }

    private fun search(
        targets: List<Target>,
        policy: JsonObject,
    ): VirtualDirector<TitleSession, SessionState> {
        val title = title()
        val header = PackHeader(title.manifest.id, SeasonId("s"), EPISODE, "", date, "")
        val options = targets.mapIndexed { index, target -> OptionDef("Option $index", targets = listOf(target)) }
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, options)
        val ops = listOf(Op.Enter(context), Op.Ask(INDEX), Op.Lock("", true))
        val pack = EpisodePack(header, ops, listOf(ask), direction = mapOf("choice.1" to policy))
        return playing(title, pack)
    }

    private companion object {
        const val INDEX = 0
        const val EPISODE = 1
        const val LIMIT = 2
        const val WAIT_MS = 300L
    }
}
