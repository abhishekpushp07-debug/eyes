package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.SessionState
import studio.engine.sitting.Proceedings
import studio.engine.sitting.RecordLine
import studio.engine.sitting.answers
import studio.engine.sitting.asks
import studio.engine.sitting.onPaper
import studio.engine.sitting.proceedings
import studio.engine.sitting.shownWords
import studio.engine.sitting.silence
import studio.engine.sitting.words
import studio.engine.vm.Input
import studio.engine.world.Answered
import studio.engine.world.Item
import studio.script.model.ir.EpisodePack
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.question

/** The speech he is making, breath by breath. A frame that shows nothing new gives the very same card again. */
public class SpeechReader {
    @Volatile
    private var last: Pair<SessionState, Card?>? = null

    public fun view(frame: SessionState): Card? {
        last?.takeIf { (before) -> before.view === frame.view }?.let { (_, card) -> return card }
        val card = frame.deliveries().firstNotNullOfOrNull { it.card() }
        last = frame to card
        return card
    }

    /**
     * The card in his hand. [ask] is the breath that is his now, and null while the room has the floor. A silence stands among
     * the [said] as null. [breaths] is how often he can speak, so he knows that something will stay unsaid.
     */
    @Suppress("LongParameterList")
    public class Card internal constructor(
        public val name: String,
        public val ask: Int?,
        public val said: PersistentList<String?>,
        public val points: PersistentList<Point>,
        /** The option that says nothing in this breath. */
        public val silence: Int?,
        public val breaths: Int,
    ) {
        /** What he has not said yet. Without an [option] he cannot say it in this breath. */
        public class Point internal constructor(
            public val words: String,
            public val option: Int?,
        )
    }
}

/** The speeches that are over and have a title, each with the row it has come to. */
internal fun SessionState.speeches(): List<Pair<Int, WrittenPaper>> = deliveries().mapNotNull { it.paper() }

private fun SessionState.deliveries(): List<Delivery> {
    val pack = view.pack ?: return emptyList()
    return Speeches.TABLE
        .of(pack)
        ?.values
        .orEmpty()
        .map { Delivery(this, pack, it) }
        .filter { it.asks.isNotEmpty() }
}

/** One speech at one frame. */
private class Delivery(
    private val frame: SessionState,
    private val pack: EpisodePack,
    private val speech: Speech,
) {
    val asks = speech.breaths.mapNotNull(pack::question)
    private val now = frame.interaction?.index?.takeIf { it in asks }

    /** His own answer is his at once, before the room has said a word. */
    private val said: List<Pair<Int, Answered>> =
        asks.mapNotNull { ask ->
            val answer = frame.answers(ask).lastOrNull()?.takeIf { it.seq <= frame.view.revealed.inc() }
            answer?.let { ask to it }
        }
    private val room: Proceedings? by lazy {
        val first = speech.breaths.first().pc
        frame.proceedings(first..speech.breaths.last().pc, pack.asks())
    }

    fun card(): SpeechReader.Card? {
        if (now == null && said.isEmpty()) return null
        if (said.lastOrNull()?.first == asks.last() || room?.left == true) return null
        val words = said.map { (ask, answer) -> label(ask, answer) }
        val offered = (said.map { it.first } + listOfNotNull(now)).flatMap(::points)
        return SpeechReader.Card(
            speech.name,
            now,
            words.toPersistentList(),
            offered
                .distinct()
                .filter { it !in words }
                .map { SpeechReader.Card.Point(it, option(it)) }
                .toPersistentList(),
            now?.let(pack::silence),
            asks.size,
        )
    }

    fun paper(): Pair<Int, WrittenPaper>? {
        val form = speech.paper ?: return null
        val room = room?.takeIf { it.over || it.left } ?: return null
        val his =
            said.map { (ask, answer) ->
                RecordLine(answer.seq, WrittenPaper.Line(words(ask, answer), form.by, answer.clock))
            }
        val lines = form.head.printed() + his.onPaper() + form.foot.printed()
        val paper =
            WrittenPaper(form.id, WrittenPaper.Kind.SPEECH, form.title, frame.episode, lines.toPersistentList())
        return room.rows
            .last()
            .item.seq to paper
    }

    /** What stood on the card. A silence is no point. */
    private fun label(
        ask: Int,
        answer: Answered,
    ): String? =
        pack.interactions[ask]
            .options[answer.option]
            .label
            .takeIf { answer.option != pack.silence(ask) }

    private fun points(ask: Int): List<String> =
        pack.interactions[ask]
            .options
            .map { it.label }
            .filterIndexed { option, _ -> option != pack.silence(ask) }

    private fun option(words: String): Int? {
        val options = pack.interactions[now ?: return null].options
        return options.indices.firstOrNull { options[it].label == words }
    }

    /** What he was heard to say, or the point when the script leaves it at that. An empty line is a silence. */
    private fun words(
        ask: Int,
        answer: Answered,
    ): String {
        val point = label(ask, answer) ?: return ""
        val speeches = RoomSpeeches(frame.view.raw.cast)
        val player = frame.view.raw.player
        val rows = room?.rows.orEmpty().filter { it.answer == Input.Choose(ask, answer.option) }
        val heard =
            rows.flatMap { row ->
                when (val item = row.item) {
                    is Item.Bubble -> {
                        listOfNotNull(item.takeIf { it.from == player }?.shownWords(frame.words()))
                    }

                    is Item.Narration -> {
                        item.beats
                            .flatMap(speeches::hear)
                            .filter { it.who == player }
                            .map { it.words }
                    }

                    else -> {
                        emptyList()
                    }
                }
            }
        return heard.joinToString(" ").ifEmpty { pack.interactions[ask].options[answer.option].say ?: point }
    }
}
