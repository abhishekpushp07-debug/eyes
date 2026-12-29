package studio.script.compiler.lower

import studio.kernel.SourceRef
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
    private var hand: Turn? = null

    /** It came before the player took the phone up, so its minute is not the one at which the episode begins. */
    fun cameAway(item: Item): Boolean =
        away.any { item.ref.line in it } || (phones != null && (item as? Item.Message)?.time?.contains(':') == false)

    /** What has to stand before [item], when its line belongs to another turn than the line before. */
    fun before(
        item: Item,
        next: Item?,
    ): Op? {
        val turn = phones?.turnAt(episode.story, item.ref.line) ?: return null
        val last = hand
        hand = turn
        if (last == null || last == turn) return null
        // A road that ends gives the phone back, unless the very next line hands it on.
        if (item is Item.BranchClose && next?.ref in notes) return null
        val fields = mapOf("phone" to turn.device.id.value, "holder" to turn.holder.value)
        return Op.Sys(SysEvent(StoryEvents.HANDOVER, fields), times[item.ref].takeIf { item.ref in notes })
    }
}
