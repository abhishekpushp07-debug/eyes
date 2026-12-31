package studio.script.compiler.lower

import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.Turn
import studio.script.compiler.sem.StoryNote
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents

/** Every change of phone becomes one silent row. With whom an episode begins stands in its table instead. */
internal class PhoneRows(
    private val phones: PhoneCast?,
    private val episode: SeasonEpisode,
    private val times: Map<SourceRef, StoryInstant>,
) {
    private val notes = episode.story.notes<StoryNote.Phone>().map { it.note.ref }
    private val away = episode.story.notes<StoryNote.Away>().map { it.lines }
    private val items = episode.ast?.items.orEmpty()
    private var hand: Turn? = null

    /** It came before the player took the phone up, so its minute is not the one at which the episode begins. */
    fun cameAway(item: Item): Boolean = away.any { item.ref.line in it }

    /** The hour on the first glass. A first message from behind midnight comes later than the phone is taken up. */
    fun opening(
        item: Item,
        clock: StoryClock?,
    ): StoryClock? {
        val taken = notes.firstOrNull()?.let(times::get) ?: return clock
        return if (clock != null && times.getValue(item.ref).date != taken.date) taken.clock else clock
    }

    /** What has to stand before [item], when its line belongs to another turn than the line before. */
    fun before(item: Item): Op? {
        val turn = phones?.turnAt(episode.story, item.ref.line) ?: return null
        val last = hand
        hand = turn
        if (last == null || last == turn) return null
        if (item is Item.BranchClose && passesOn(item)) return null
        val fields = mapOf("phone" to turn.device.id.value, "holder" to turn.holder.value)
        return Op.Sys(SysEvent(StoryEvents.HANDOVER, fields), times[item.ref].takeIf { item.ref in notes })
    }

    /** A road that ends gives the phone back, unless other phones follow before anything happens on it. */
    private fun passesOn(end: Item.BranchClose): Boolean {
        var road = false
        var visit = false
        for (item in items.dropWhile { it != end }.drop(ITSELF)) {
            when {
                item.ref in notes -> {
                    if (road) visit = true else return true
                }

                item is Item.BranchOpen || item is Item.BranchClose -> {
                    road =
                        (item is Item.BranchOpen).also { visit = false }
                }

                item !is Item.Note && !visit -> {
                    return false
                }
            }
        }
        return false
    }

    private companion object {
        const val ITSELF = 1
    }
}
