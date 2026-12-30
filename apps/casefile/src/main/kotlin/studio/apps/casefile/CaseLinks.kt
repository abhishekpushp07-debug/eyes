package studio.apps.casefile

import studio.engine.phone.Phones
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppRoute

/** A page on top of the first one. It names its thing and holds no copy, so a new reveal never turns the page. */
internal sealed interface Leaf {
    data object Search : Leaf

    data class Paper(
        val pin: PinId,
    ) : Leaf

    data class Held(
        val episode: Int,
        val interaction: Int,
    ) : Leaf
}

internal val CaseFile.Exhibit.leaf: Leaf get() = Leaf.Paper(pin)
internal val CaseFile.Fact.leaf: Leaf get() = Leaf.Held(answer.episode, answer.interaction)

internal fun CaseFile.paper(leaf: Leaf.Paper): CaseFile.Exhibit? = exhibits.firstOrNull { it.pin == leaf.pin }

internal fun CaseFile.fact(leaf: Leaf.Held): CaseFile.Fact? = proved.firstOrNull { it.leaf == leaf }

internal fun CaseFile.has(leaf: Leaf): Boolean =
    when (leaf) {
        Leaf.Search -> true
        is Leaf.Paper -> paper(leaf) != null
        is Leaf.Held -> fact(leaf) != null
    }

/** What a line of the first page opens. Something he decided has no page, because its words are all there is. */
internal fun CaseFile.leaf(moment: CaseFile.Moment): Leaf? =
    when (moment.kind) {
        MomentKind.FOUND -> exhibits.filter { it.title == moment.words }.closest(moment) { it.at }?.leaf
        MomentKind.PROVED -> proved.filter { it.answer.said == moment.words }.closest(moment) { it.answer.at }?.leaf
        else -> null
    }

private fun <T> List<T>.closest(
    moment: CaseFile.Moment,
    at: (T) -> StoryInstant?,
): T? = firstOrNull { at(it) == moment.at } ?: firstOrNull()

/**
 * The message that brought it, in the conversation where he read it. The rows of earlier evenings stand further up in the
 * same conversation, under keys below every row of tonight. A paper that lay in another app is found in that app.
 * From one phone no link leads to another.
 */
internal suspend fun TitleSession.origin(
    exhibit: CaseFile.Exhibit,
    title: TitlePack,
): AppRoute? {
    val chat =
        title.cast.threads.firstOrNull { it.id == exhibit.thread } ?: return exhibit.app?.let { AppRoute(it) }
    if (!Phones.holds(state.value, OpContext.InThread(chat.id))) return null
    val line =
        history(chat.id).firstOrNull { it.episode == exhibit.episode && it.item.seq == exhibit.row } ?: return null
    val tonight = line.episode == state.value.episode.episode
    return AppRoute(chat.host, chat.id, if (tonight) line.item.seq.toLong() else Int.MIN_VALUE.toLong() - line.seq)
}
