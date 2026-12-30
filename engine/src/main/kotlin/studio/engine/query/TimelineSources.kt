package studio.engine.query

import studio.engine.edit.kept
import studio.engine.phone.hasHeld
import studio.engine.phone.holds
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.recordIn
import studio.script.model.words.CallWords

/** Something the player holds, in the words he can read on it, and the place where he found it. */
internal class Kept(
    val source: Target,
    val text: String,
    val from: String,
    val sent: Sent? = null,
    /** How a call went, in the word of the file, and all that is printed behind it. */
    val call: List<String>? = null,
)

internal class Sent(
    val seq: Int,
    val thread: ThreadId,
    val by: ContactId,
    val at: StoryInstant,
)

/** Everything kept in one frame, or with [all] everything that could be: a thing that is not revealed is in neither. */
internal class KeptThings(
    private val session: TitleSession,
    private val frame: SessionState,
    private val pack: EpisodePack,
    private val all: Boolean,
) {
    private val pins = frame.visiblePins()
    private val known = session.knownFiles(frame)
    private val here: FileDirectory? = session.revealedFiles(frame)
    private val pages = mutableMapOf<AssetId, ArgumentFile?>()
    private val calls = mutableMapOf<AssetId, List<List<String>>?>()
    private val words by lazy { Lexicon.layered(ENGLISH, Lexicon(frame.view.raw.lexicon)) }

    /** What lies on another phone could be kept no more, but what he has kept there he has. */
    val messages: List<Kept> =
        if (all) {
            val kept = pins.saved.mapTo(mutableSetOf()) { it.thread to it.seq }
            frame.view.raw.threads.keys
                .sortedBy { it.value }
                .flatMap { thread ->
                    val here = frame.view.holds(OpContext.InThread(thread))
                    bubbles(thread).filter { here || thread to it.seq in kept }.mapNotNull { message(thread, it) }
                }
        } else {
            val said = pins.saved.distinctBy { it.thread to it.seq }
            said.sortedWith(compareBy({ it.thread.value }, { it.seq })).mapNotNull(::message)
        }

    fun find(source: Target): Kept? =
        when (source) {
            is Target.Message -> {
                messages.firstOrNull { it.says(source) }
            }

            is Target.Pin -> {
                clue(source)
            }

            is Target.Line -> {
                passage(source.file, source).takeIf {
                    inReach(source.file) ||
                        source in frame.viewState.linePins
                }
            }

            is LogRowTarget -> {
                if (inReach(source.file) ||
                    source in frame.viewState.player.rowPins
                ) {
                    row(source)
                } else {
                    null
                }
            }

            else -> {
                null
            }
        }

    private fun inReach(file: AssetId): Boolean = all && here?.files.orEmpty().any { it.id == file }

    /** A clock's error is known when the sentence that tells it can be read, whether it is kept or not. */
    fun read(source: Target): Timelines.Told? =
        when (source) {
            is Target.Message -> {
                bubbles(
                    source.thread,
                ).find { it.words() == source.fragment }?.let { message(source.thread, it) }
            }

            is Target.Line -> {
                passage(source.file, source)
            }

            is LogRowTarget -> {
                passage(source.file, source)
            }

            else -> {
                find(source)
            }
        }?.let { Timelines.Told(it.text, it.from) }

    /** With the words and the minute it had when he kept it: whoever changes a message later speaks a second time. */
    private fun message(pin: PlayerPin): Kept? = (frame.kept(pin) as? Item.Bubble)?.let { message(pin.thread, it) }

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
        pages.getOrPut(id) {
            known
                ?.visible
                ?.files
                ?.singleOrNull { it.id == id }
                ?.let(pack::filePage)
        }

    private fun passage(
        file: AssetId,
        source: Target,
    ): Kept? {
        val page = page(file) ?: return null
        val text = page.passages.firstOrNull { it.first == source }?.second ?: return null
        return Kept(source, text, page.file.details.name)
    }

    /** The time of a row stands on the line already, so its words begin behind it. */
    private fun row(source: LogRowTarget): Kept? {
        val row = passage(source.file, source) ?: return null
        val call = calls(source.file)?.getOrNull(source.number.dec())
        val text = call?.let { CallWords.line(it, words) } ?: row.text.substringAfter(BEHIND_TIME)
        return Kept(source, text, row.from, call = call)
    }

    /** An operator's list is read once for a frame, and not again for each of its rows. */
    private fun calls(file: AssetId): List<List<String>>? =
        calls.getOrPut(file) {
            val log = page(file)?.file?.source as? FileContent.Log
            log?.let { CallWords.printed(pack.direction[it.recordIn(pack.header)]) }
        }

    /** The rows of an old chat lie in the thread before he has the file that opens it. */
    private fun bubbles(thread: ThreadId) =
        frame.view
            .items(OpContext.InThread(thread))
            .asSequence()
            .filter { frame.view.hasHeld(thread) }
            .filterIsInstance<Item.Bubble>()
            .filter { it.seq >= FIRST_ARGUMENT_ROW || session.archiveFragment(frame, thread, it, known) != null }
}

/** The book writes a message out in full. One that only repeats its words is another message. */
private fun Kept.says(message: Target.Message): Boolean = sent?.thread == message.thread && text == message.fragment

/** What stands in the bubble. A transcript nobody has opened is not a word the player can read. */
private fun Item.Bubble.words(): String {
    val media = body as? Body.Media ?: return searchableText()
    return media.caption.ifBlank { searchableText().removeSuffix(media.transcript.orEmpty()).trim() }
}

private const val BEHIND_TIME = " · "

/** For whoever asks without the words of a phone. */
private val ENGLISH = Words.of(null)
