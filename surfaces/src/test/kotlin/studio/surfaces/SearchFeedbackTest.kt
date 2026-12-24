package studio.surfaces

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.search.PhoneSearch
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.surfaces.search.displayText
import kotlin.test.Test

internal class SearchFeedbackTest {
    @Test
    fun confirmedMissesExposeOnlyTheCurrentQuestionsRevealedChoices() {
        ToolSession(::withFallback).use { route ->
            route.toSearch()
            val frame = route.state
            val feedback = SearchFeedback(route.session)
            val target = route.choice.options.first().targets.filterIsInstance<Target.Message>().first()
            val rows = frame.view.items(OpContext.InThread(target.thread)).filterIsInstance<Item.Bubble>()
            val found = rows.first { Fold.normalize(target.fragment) in Fold.normalize(it.body.displayText()) }
            val unrelated = rows.first { it !== found && it.body is Body.Text }
            check(feedback.options(frame).isEmpty())
            PhoneSearch(route.session, route.title).use { search ->
                repeat(LIMIT) { count ->
                    check(feedback.options(frame).isEmpty())
                    check(search.confirm(frame, target.thread, unrelated.seq, { feedback.record(frame) }, { error("Input on miss") }))
                    if (count == ZERO) route.time.advance(PAST_HINT)
                    route.verify()
                }
            }
            val option = feedback.options(frame).single { it.index == ZERO }
            var accepted = false
            route.play(Input.Submit(route.index, target.thread, found.seq)) {
                check(feedback.confirm(frame, option) { accepted = it })
            }
            check(accepted && feedback.options(route.state).isEmpty())
            check(!feedback.confirm(frame, option) { error("Expired choice") })
            route.verify()
        }
    }

    private fun withFallback(pack: EpisodePack): EpisodePack {
        val source = beforeComparison(pack)
        val index = source.interactions.indexOfFirst { it.tool == "search" }
        val pc = source.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        check(pc in source.ops.indices)
        val key = "choice.$pc"
        val policy = JsonObject(source.direction[key].orEmpty() + ("missLimit" to JsonPrimitive(LIMIT)))
        return EpisodePack(
            source.header,
            source.ops,
            source.interactions,
            source.pages,
            source.pins,
            source.places,
            source.assets,
            source.direction + (key to policy),
            source.infoPages,
        )
    }

    private companion object {
        const val LIMIT = 2
        const val PAST_HINT = 2_100L
    }
}
