package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.matches
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/** Something the player holds, in the words he can read on it, and the place where he found it. */
internal class Kept(
    val source: Target,
    val text: String,
    val from: String,
    val sent: Sent? = null,
)

internal class Sent(
    val seq: Int,
    val thread: ThreadId,
    val by: ContactId,
    val at: StoryInstant,
)

/** Everything kept in one frame, or with [all] everything that could be: a thing that is not revealed is in neither. */
internal class KeptThings(
    session: TitleSession,
    private val frame: SessionState,
    private val pack: EpisodePack,
    private val all: Boolean,
) {
    private val pins = frame.visiblePins()
    private val directory: FileDirectory? = session.revealedFiles(frame)
    private val pages = mutableMapOf<AssetId, ArgumentFile?>()
    val messages: List<Kept> =
        if (all) {
            frame.view.raw.threads.keys
                .sortedBy { it.value }
                .flatMap { thread -> bubbles(thread).mapNotNull { message(thread, it) } }
        } else {
            pins.saved.sortedWith(compareBy({ it.thread.value }, { it.seq })).mapNotNull(::message)
        }

    fun find(source: Target): Kept? =
        when (source) {
            is Target.Message -> messages.firstOrNull { source.matches(it.source) }
            is Target.Pin -> clue(source)
            is Target.Line -> passage(source.file, source).takeIf { all || source in frame.viewState.linePins }
            is LogRowTarget -> row(source).takeIf { all || source in frame.viewState.player.rowPins }
            is Target.File -> page(source.id)?.file?.details?.let { Kept(source, it.name, it.name) }
            else -> null
        }

    /** A clock's error is known when the sentence that tells it can be read, whether it is kept or not. */
    fun readable(source: Target): Boolean =
        when (source) {
            is Target.Message -> {
                bubbles(
                    source.thread,
                ).any { source.matches(Target.Message(source.thread, it.words())) }
            }

            is Target.Line -> {
                passage(source.file, source) != null
            }

            is LogRowTarget -> {
                passage(source.file, source) != null
            }

            else -> {
                find(source) != null
            }
        }

    private fun message(pin: PlayerPin): Kept? {
        val rows = frame.view.items(OpContext.InThread(pin.thread))
        return (
            rows.getOrNull(
                rows.binarySearchBy(pin.seq) { it.seq },
            ) as? Item.Bubble
        )?.let { message(pin.thread, it) }
    }

    private fun message(
        thread: ThreadId,
        row: Item.Bubble,
    ): Kept? {
        val at = row.at ?: return null
        val label = frame.sourceLabel(thread) ?: return null
        val words = row.words()
        return Kept(Target.Message(thread, words), words, label, Sent(row.seq, thread, row.from, at))
    }

    private fun clue(source: Target.Pin): Kept? {
        if (source.id !in pins.held) return null
        val pin = pack.pins.firstOrNull { it.id == source.id } ?: return null
        return Kept(source, pin.description, pin.title)
    }

    private fun page(id: AssetId): ArgumentFile? =
        pages.getOrPut(id) { directory?.files?.singleOrNull { it.id == id }?.let(pack::filePage) }

    private fun passage(
        file: AssetId,
        source: Target,
    ): Kept? {
        val page = page(file) ?: return null
        val text = page.passages.firstOrNull { it.first == source }?.second ?: return null
        return Kept(source, text, page.file.details.name)
    }

    /** The time of a row stands on the line already, so its words begin behind it. */
    private fun row(source: LogRowTarget): Kept? =
        passage(source.file, source)?.let { Kept(source, it.text.substringAfter(BEHIND_TIME), it.from) }

    private fun bubbles(thread: ThreadId) =
        frame.view
            .items(OpContext.InThread(thread))
            .asSequence()
            .filterIsInstance<Item.Bubble>()
}

/** A transcript nobody has opened is not a word the player can read. */
private fun Item.Bubble.words(): String {
    val transcript = (body as? Body.Media)?.transcript ?: return searchableText()
    return searchableText().removeSuffix(transcript).trim()
}

private const val BEHIND_TIME = " · "
