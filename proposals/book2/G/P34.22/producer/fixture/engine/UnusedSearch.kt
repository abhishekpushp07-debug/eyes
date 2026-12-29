package studio.engine.search

import studio.engine.director.RevealedWorld
import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.StoryInstant

/** Fail on any ordinary keyword query or writer dispatch in date mode. */
internal class Query<T>
internal class Hit<T>
internal class RevealedSearch {
    companion object {
        fun empty(earlier: EarlierMessages?): RevealedSearch = error("ordinary index")
    }
    fun update(rows: Map<Ctx, List<Item>>, text: List<DisplayedText>): RevealedSearch = error("update")
    fun query(request: Query<Ctx>): List<Hit<Ctx>> = error("query")
    fun countMessages(from: StoryInstant, to: StoryInstant): Int = error("count")
    fun messageAnswer(view: RevealedWorld, at: Location<Ctx>, allowed: (InteractionView) -> Boolean): Input.Submit? =
        error("answer")
}
