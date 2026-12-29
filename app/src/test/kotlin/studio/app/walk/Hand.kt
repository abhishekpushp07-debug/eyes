package studio.app.walk

import studio.engine.query.ArgumentFile
import studio.engine.query.GalleryView
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

/** What the story waits for, and the answer of the road. A hand reads names here, and gives the answer on the glass alone. */
@Suppress("LongParameterList") // All that a hand may know.
internal class Asked(
    val input: Input,
    val frame: SessionState,
    val title: TitlePack,
    val pack: EpisodePack,
    val words: Lexicon,
    /** Opens a conversation from wherever the player is. */
    val goTo: (ThreadId) -> Unit,
    /** Opens an app by its kind. */
    val open: (String) -> Unit,
    /** The papers and the pictures that lie open to the player now. */
    val files: () -> List<ArgumentFile>,
    val gallery: () -> GalleryView?,
) {
    /** The same question with another answer. */
    fun with(other: Input) = Asked(other, frame, title, pack, words, goTo, open, files, gallery)

    val question: InteractionView get() = frame.interaction ?: throw Lost("Nothing is asked")

    /** What stands on the option that the road takes. */
    fun label(option: Int): String =
        question.options.singleOrNull { it.index == option }?.label ?: throw Lost("Option $option is not shown")

    /** The name of the way to answer: a tool by its kind, everything else by one of [Ways]. */
    val way: String
        get() =
            when (input) {
                Input.Send -> Ways.SEND
                is Input.Fill -> Ways.PAGE
                is Input.PinIt -> Ways.CLAIM
                is Input.Dismiss -> Ways.DISMISS
                else -> question.way
            }
}

internal val InteractionView.way: String get() = tool.takeIf { present == Presentation.TOOL } ?: present.way

internal val Presentation.way: String
    get() =
        when (this) {
            Presentation.CARD, Presentation.DIALOG, Presentation.TOOL -> Ways.CARD
            Presentation.REPLY -> Ways.REPLY
            Presentation.PROOF -> Ways.PROOF
            Presentation.ACTION -> Ways.ACTION
        }

/** The ways to answer that are no tool. */
internal object Ways {
    const val SEND = "send"
    const val PAGE = "page"
    const val CLAIM = "claim"
    const val DISMISS = "dismiss"
    const val CARD = "card"
    const val REPLY = "reply"
    const val PROOF = "proof"
    const val ACTION = "action"
}

/**
 * Answers one kind of question as a person does: it finds things by what is written on them and touches them. It never
 * calls the session. What it cannot find is a [Lost], and that is the finding.
 */
internal interface Hand {
    /** The kind of a tool, or one of [Ways]. */
    val answers: Set<String>

    fun play(
        glass: Glass,
        asked: Asked,
    )
}
