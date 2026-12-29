package studio.panel.round

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.panel.BrokenHow
import studio.panel.GroupCounts
import studio.panel.PanelDay
import studio.panel.PanelFact
import studio.panel.PanelLine
import studio.panel.PanelReply
import studio.panel.PanelWords
import studio.panel.ReplyAbout

/** What has become of a remark. Every state but the first closes it, and none is closed in silence. */
@Serializable
public enum class RemarkState {
    @SerialName("open")
    OPEN,

    /** The next build is different here. */
    @SerialName("changed")
    CHANGED,

    /** It stays as it is, and he is told why: he should not think that nobody heard him. */
    @SerialName("kept")
    KEPT,

    /** Nobody here knows what he meant, and he is asked. */
    @SerialName("not understood")
    NOT_UNDERSTOOD,
}

/** What a remark stands on. Without one of these three there is no remark. */
@Serializable
public sealed interface RemarkGround {
    /** So many were [lost] of the [players] who came there. */
    @Serializable
    @SerialName("count")
    @ConsistentCopyVisibility
    public data class Count internal constructor(
        val lost: Int,
        val players: Int,
    ) : RemarkGround {
        init {
            require(players >= GroupCounts.SMALLEST && lost in ONE..players)
        }
    }

    /** One player ticked a sentence that day. The sentence stays in his own file, so that it goes when he goes. */
    @Serializable
    @SerialName("words")
    @ConsistentCopyVisibility
    public data class Words internal constructor(
        val day: PanelDay,
    ) : RemarkGround

    /** Of the [players] who came there it broke under so many. It is not the story that has to answer for it. */
    @Serializable
    @SerialName("broke")
    @ConsistentCopyVisibility
    public data class Broke internal constructor(
        val how: BrokenHow,
        val under: Int,
        val players: Int,
    ) : RemarkGround {
        init {
            require(players >= GroupCounts.SMALLEST && under in ONE..players)
        }
    }

    public companion object {
        private const val ONE = 1

        public fun of(
            counts: GroupCounts<PanelFact>?,
            how: BrokenHow,
        ): RemarkGround? =
            PanelFact.Broke(how).let { broke ->
                counts?.takeIf { broke in it.answers }?.let { Broke(how, it.of(broke), it.players) }
            }

        public fun of(counts: GroupCounts<PanelFact>?): RemarkGround? =
            counts?.takeIf { PanelFact.Loss.ANY in it.answers }?.let { Count(it.of(PanelFact.Loss.ANY), it.players) }

        public fun of(words: PanelWords): RemarkGround? =
            if (words.ticked && words.text.isNotBlank()) Words(words.day) else null
    }
}

/** One line of the script, which can be several operations of the build, and what the story's clock said there. */
@Serializable
public data class RemarkPlace(
    val at: PanelLine,
    val until: Int = at.line,
    val clock: String = "",
)

/** [said] is the sentence for the person who made the remark. He reads it in the next build. */
@Serializable
public data class RemarkStep(
    val state: RemarkState,
    val round: Int,
    val said: String? = null,
) {
    /**
     * An open remark is closed with a sentence, and a closed one can only be opened again: whoever changes his mind says
     * so first. No round is gone back to.
     */
    internal fun follows(last: RemarkStep): Boolean {
        val closes = state != RemarkState.OPEN
        return round >= last.round && closes == (last.state == RemarkState.OPEN) && !(closes && said.isNullOrBlank())
    }
}

@ConsistentCopyVisibility
public data class Remark internal constructor(
    val number: Int,
    val place: RemarkPlace,
    val phase: PhaseOf,
    val ground: RemarkGround,
    val steps: List<RemarkStep>,
) {
    public val state: RemarkState get() = steps.last().state

    /** What broke is mended, or somebody writes down why it is not. Nobody is asked what he meant by it. */
    internal fun takes(step: RemarkStep): Boolean {
        val broke = ground is RemarkGround.Broke
        return step.follows(steps.last()) && !(broke && step.state == RemarkState.NOT_UNDERSTOOD)
    }

    private fun about(state: RemarkState): ReplyAbout? =
        when (state) {
            RemarkState.OPEN -> null
            RemarkState.CHANGED -> if (ground is RemarkGround.Broke) ReplyAbout.MENDED else ReplyAbout.CHANGED
            RemarkState.KEPT -> if (ground is RemarkGround.Broke) ReplyAbout.NOT_MENDED else ReplyAbout.KEPT
            RemarkState.NOT_UNDERSTOOD -> ReplyAbout.ASKED
        }

    /** What he is told after [round], and nothing while the remark was still open then. */
    internal fun reply(round: Int): PanelReply? {
        val step = steps.lastOrNull { it.round <= round } ?: return null
        val about = about(step.state) ?: return null
        return step.said?.let { PanelReply(place.at, place.until, place.clock, it, about) }
    }
}

/**
 * Every remark of every round. The file is only ever added to, so what was said to somebody can always be read again.
 * Each function gives the line to add, with its line break in front, and nothing when that step makes no sense.
 */
public class Remarks private constructor(
    public val all: List<Remark>,
    /** The numbers of the lines that say nothing, so that somebody looks: a remark never gets lost in silence. */
    public val unread: List<Int>,
) {
    public fun make(
        round: Int,
        place: RemarkPlace,
        phase: PhaseOf,
        ground: RemarkGround,
    ): String? = line(Row.Made((all.maxOfOrNull { it.number } ?: NONE).inc(), round, place, phase, ground))

    public fun step(
        remark: Int,
        step: RemarkStep,
    ): String? = line(Row.Became(remark, step))

    /**
     * What the build after [round] says to its players. A remark closed in an earlier round is still among them: whoever
     * left out a build would never hear of it, and on the phone nobody reads a reply twice.
     */
    public fun replies(round: Int): List<PanelReply> = all.mapNotNull { it.reply(round) }

    private fun line(row: Row): String? = with(row)?.let { "\n" + json.encodeToString(Row.serializer(), row) }

    private fun with(row: Row): Remarks? =
        when (row) {
            is Row.Made -> {
                val first = RemarkStep(RemarkState.OPEN, row.round)
                val remark = Remark(row.remark, row.place, row.phase, row.ground, listOf(first))
                Remarks(all + remark, unread).takeIf { row.round > NONE && all.none { it.number == row.remark } }
            }

            is Row.Became -> {
                val old = all.find { it.number == row.remark }?.takeIf { it.takes(row.step) }
                val new = old?.copy(steps = old.steps + row.step)
                new?.let { Remarks(all.map { if (it === old) new else it }, unread) }
            }
        }

    @Serializable
    private sealed interface Row {
        @Serializable
        @SerialName("made")
        class Made(
            val remark: Int,
            val round: Int,
            val place: RemarkPlace,
            val phase: PhaseOf,
            val ground: RemarkGround,
        ) : Row

        @Serializable
        @SerialName("became")
        class Became(
            val remark: Int,
            val step: RemarkStep,
        ) : Row
    }

    public companion object {
        public const val FILE: String = "remarks.jsonl"
        private const val NONE = 0
        private val json =
            Json {
                classDiscriminator = "kind"
                ignoreUnknownKeys = true
                explicitNulls = false
            }

        public fun read(text: String): Remarks =
            text.lines().foldIndexed(Remarks(emptyList(), emptyList())) { index, remarks, line ->
                when {
                    line.isBlank() -> remarks
                    else -> parse(line)?.let(remarks::with) ?: Remarks(remarks.all, remarks.unread + index.inc())
                }
            }

        private fun parse(line: String): Row? =
            try {
                json.decodeFromString(Row.serializer(), line)
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
