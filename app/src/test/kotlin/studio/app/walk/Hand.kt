package studio.app.walk

import studio.engine.phone.Examination
import studio.engine.phone.examination
import studio.engine.query.GalleryView
import studio.engine.query.InteractionView
import studio.engine.query.gallery
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable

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
    private val session: () -> TitleSession,
) {
    private val now: SessionState get() = session().state.value

    /** The question still waits for him. */
    val waits: Boolean get() = now.committedInputs == frame.committedInputs

    /** The papers and the pictures that lie open to the player now. */
    fun files(): List<FileDef> = session().revealedFiles(now)?.files.orEmpty()

    fun gallery(): GalleryView? = session().gallery(now, title)

    /** What stands in the feed of this phone now. */
    fun posts(): List<Social.PostView> {
        val app = title.manifest.apps.firstOrNull { it.kind == "social" } ?: return emptyList()
        return Social.feed(now, app.id).entries.filterIsInstance<Social.PostView>()
    }

    private fun visit(): Examination? = session().examination(now, title)

    /** What is left of his time with somebody else's phone. Null: nobody counts it. */
    fun minutes(): Int? = visit()?.left

    /** The conversations on that phone in which something stands. */
    fun chats(): List<ThreadId> {
        val phone = visit()?.exam?.phone ?: return emptyList()
        val all =
            PhonesTable.TABLE
                .of(title)
                ?.device(phone)
                ?.threads
                .orEmpty()
        return all.filter { now.view.items(OpContext.InThread(it)).isNotEmpty() }
    }

    /** The same question, answered in another way. */
    fun with(other: Input) = Asked(other, frame, title, pack, words, goTo, open, session)

    val question: InteractionView get() = frame.interaction ?: throw Lost("Nothing is asked")

    /** What stands on the option that the road takes. */
    fun label(option: Int): String =
        question.options.singleOrNull { it.index == option }?.label ?: throw Lost("Option $option is not shown")

    /** The name of the way to answer: a tool by its kind, everything else by one of [Ways]. */
    val way: String get() = input.way(::question)
}

internal fun Input.way(question: () -> InteractionView): String =
    when (this) {
        Input.Send -> Ways.SEND
        is Input.Fill -> Ways.PAGE
        is Input.PinIt -> Ways.CLAIM
        is Input.Dismiss -> Ways.DISMISS
        is Input.Timeout -> Ways.WAIT
        else -> question().way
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
    const val WAIT = "wait"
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

    /** Its page holds the options themselves, so nobody needs the list under the bar. */
    val showsOptions: Boolean get() = false

    fun play(
        glass: Glass,
        asked: Asked,
    )
}
