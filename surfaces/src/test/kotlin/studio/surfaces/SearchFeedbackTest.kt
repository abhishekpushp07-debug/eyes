package studio.surfaces

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.submitAnswer
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.displayText
import studio.surfaces.search.lookup
import kotlin.test.Test

internal class SearchFeedbackTest {
    @Test
    fun confirmedMissesExposeOnlyTheCurrentQuestionsRevealedChoices() {
        ToolSession { withFallback(it, "missLimit", JsonPrimitive(LIMIT)) }.use { route ->
            route.toSearch()
            val frame = route.state
            val feedback = SearchFeedback(route.session)
            val target = route.firstMessageTarget()
            val rows = frame.view.items(OpContext.InThread(target.thread)).filterIsInstance<Item.Bubble>()
            val found = rows.first { Fold.normalize(target.fragment) in Fold.normalize(it.body.displayText()) }
            val unrelated = route.unrelatedMessage(target.thread)
            check(feedback.options(frame).isEmpty())
            PhoneSearch(route.session, route.title).use { search ->
                repeat(LIMIT) { count ->
                    check(feedback.options(frame).isEmpty())
                    check(
                        search.confirm(
                            frame,
                            target.thread,
                            unrelated.seq,
                            { feedback.record(frame) },
                            { error("Input on miss") },
                        ),
                    )
                    if (count == ZERO) route.time.advance(PAST_HINT)
                    route.verify()
                }
            }
            check(feedback.choices.statistics(frame) == mapOf(route.index to LIMIT))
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

    @Test
    fun browsingAndModalMissesShareOneLimitAndOnlyNamedAnswersEnterTheJournal() {
        ToolSession { withFallback(it, "missLimit", JsonPrimitive(LIMIT)) }.use { route ->
            route.toSearch()
            val frame = route.state
            val feedback = SearchFeedback(route.session)
            val target = route.firstMessageTarget()
            val unrelated = route.unrelatedMessage(target.thread)
            val miss = Input.Submit(route.index, target.thread, unrelated.seq)
            val invalid = miss.copy(seq = Int.MAX_VALUE)
            check(!route.session.submitAnswer(frame.copy(), miss) { error("Old frame") })
            check(!route.session.submitAnswer(frame, invalid) { error("Unrevealed row") })
            check(route.session.submitAnswer(frame, miss, feedback.choices::missed))
            check(feedback.options(frame).isEmpty())
            PhoneSearch(route.session, route.title).use { search ->
                check(search.confirm(frame, target.thread, unrelated.seq, { feedback.record(frame) }) { error("Miss") })
            }
            check(feedback.choices.statistics(frame) == mapOf(route.index to LIMIT))
            check(feedback.options(frame).isNotEmpty())
            route.verify()
            val rows = frame.view.items(OpContext.InThread(target.thread)).filterIsInstance<Item.Bubble>()
            val found = rows.first { Fold.normalize(target.fragment) in Fold.normalize(it.body.displayText()) }
            val named = Input.Submit(route.index, target.thread, found.seq)
            route.play(named) { check(route.session.submitAnswer(frame, named) { error("Named answer") }) }
            route.verify()
            check(!route.session.submitAnswer(frame, miss) { error("Closed prompt") })
        }
    }

    @Test
    fun delaySurvivesMinimizeRestoreAndJumpButAnExpiredRowCannotSubmit() {
        ToolSession { withFallback(it, "optionDelayMs", JsonPrimitive(DELAY_MS)) }.use { route ->
            route.toSearch()
            val feedback = SearchFeedback(route.session)
            val original = route.state
            feedback.elapsed(original, DELAY_MS.dec())
            check(feedback.options(original).isEmpty())
            val target = route.firstMessageTarget()
            val seq = route.jumpToAnswer(target, feedback)
            val current = route.state
            check(feedback.options(current).isNotEmpty())
            check(feedback.choices.statistics(current).isEmpty())
            val option = feedback.options(current).single { it.index == ZERO }
            feedback.elapsed(current, NO_ELAPSED)
            check(feedback.options(current).single { it.index == ZERO } === option)
            check(!feedback.confirm(current, option.copy()) { error("Unpublished row") })
            var accepted = false
            route.play(Input.Submit(route.index, target.thread, seq)) {
                check(feedback.confirm(current, option) { accepted = it })
            }
            feedback.elapsed(original, PAST_HINT)
            check(accepted && feedback.options(route.state).isEmpty())
            check(!feedback.confirm(current, option) { error("Retired row") })
            route.verify()
        }
    }

    private fun ToolSession.firstMessageTarget(): Target.Message =
        choice.options
            .first()
            .targets
            .filterIsInstance<Target.Message>()
            .first()

    private fun ToolSession.jumpToAnswer(
        target: Target.Message,
        feedback: SearchFeedback,
    ): Int {
        val navigation =
            SearchSurface<ThreadId> {
                thread,
                _,
                ->
                session.intent(Intent.Focus(OpContext.InThread(thread)))
            }
        val fragment = Fold.normalize(target.fragment)
        val word = fragment.split(' ').maxBy(String::length)
        SearchResults(session, navigation).use { page ->
            page.minimize()
            check(page.minimized && feedback.options(state).isEmpty())
            feedback.elapsed(state, DELAY_MS)
            check(feedback.options(state).isNotEmpty())
            page.restore()
            page.change(word, SearchScope(target.thread), NO_ELAPSED)
            PhoneSearch(session, title).use { index ->
                check(runBlocking { page.refresh(SearchState.DEBOUNCE_MS) { index.lookup(it, state) } })
            }
            val item =
                page.rows.single {
                    fragment in
                        Fold.normalize(
                            checkNotNull(it.current(state)).body.displayText(),
                        )
                }
            check(page.open(item) && navigation.minimized)
            settle()
            check(state.director.focus == OpContext.InThread(target.thread))
            page.restore()
            check(!page.minimized && !navigation.minimized)
            return item.address.seq.toInt()
        }
    }

    @Test
    fun explicitPolicyOverridesMissCountAndElapsedTime() {
        for (policy in listOf("always", "never")) {
            ToolSession { withFallback(it, "optionPolicy", JsonPrimitive(policy)) }.use { route ->
                route.toSearch()
                val feedback = SearchFeedback(route.session)
                val frame = route.state
                val allowed = policy == "always"
                check(feedback.options(frame).isNotEmpty() == allowed)
                repeat(ATTEMPTS) { feedback.record(frame) }
                check(feedback.choices.costs(frame).isEmpty())
                feedback.elapsed(frame, PAST_HINT)
                check(feedback.options(frame).isNotEmpty() == allowed)
                route.verify()
            }
        }
    }

    @Test
    fun localMissCostsAreScopedToTheCurrentPublishedFrameAndUseWideTotals() {
        ToolSession { withFallback(it, "missCost", JsonPrimitive(Int.MAX_VALUE)) }.use { route ->
            route.toSearch()
            val frame = route.state
            val feedback = SearchFeedback(route.session)
            check(frame.toolMissCost(route.index.inc()) == ZERO)
            check(frame.copy(director = frame.director.copy(locked = true)).toolMissCost(route.index) == ZERO)
            repeat(ATTEMPTS) { feedback.record(frame) }
            val total = ATTEMPTS.toLong() * Int.MAX_VALUE
            check(feedback.choices.costs(frame) == mapOf(route.index to total))
            check(feedback.choices.costs(frame.copy()).isEmpty())
            route.verify()
        }
    }

    private fun withFallback(
        pack: EpisodePack,
        field: String,
        value: JsonPrimitive,
    ): EpisodePack {
        val source = beforeComparison(pack)
        val index = source.interactions.indexOfFirst { it.tool == "search" }
        val pc = source.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        check(pc in source.ops.indices)
        val key = "choice.$pc"
        val current = source.direction[key].orEmpty() - setOf("optionPolicy", "optionDelayMs", "missLimit")
        val policy = JsonObject(current + (field to value))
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
        const val ATTEMPTS = 4
        const val DELAY_MS = 300L
        const val NO_ELAPSED = 0L
        const val PAST_HINT = 2_100L
    }
}
