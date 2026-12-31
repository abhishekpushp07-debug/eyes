package studio.panel.round

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation

/** What has to change: the words, what was built round them, or the reader cannot tell yet. */
@Serializable
public enum class Hands {
    @SerialName("writer")
    WRITER,

    @SerialName("builder")
    BUILDER,

    @SerialName("both")
    BOTH,
}

/** The number of the [phase] in the plan of the studio, and whose [by] it is. A proposal: who reads the remark decides. */
@Serializable
public data class PhaseOf(
    val phase: Int,
    val by: Hands,
) {
    /** What the phase is about, in the words of somebody who does not know the plan. */
    public val name: String get() = Part.entries.find { it.phase == phase }?.shown ?: "Phase $phase of the plan"

    public companion object {
        /**
         * What stood on the screen says who built it. But whoever asks "who is this?", has too much at once or does not
         * believe it was lost by the words, whatever tool stood beside them.
         */
        public fun of(
            pack: EpisodePack,
            operation: Int,
            why: LostWhy? = null,
        ): PhaseOf {
            val words = why != null && why != LostWhy.WHAT_TO_DO
            val part = if (words) story(pack.header.episode) else pack.part(operation)
            return PhaseOf(part.phase, if (words) Hands.WRITER else Hands.BOTH)
        }

        /** The app falls over at what stood on the screen. The other two are the save's. All of it is the builder's. */
        public fun of(
            pack: EpisodePack,
            operation: Int,
            how: BrokenHow,
        ): PhaseOf {
            val part =
                when (how) {
                    BrokenHow.FELL -> pack.part(operation)
                    BrokenHow.RESTARTED, BrokenHow.BACKUP -> Part.SAVES
                }
            return PhaseOf(part.phase, Hands.BUILDER)
        }

        /** Nothing for a kind of tool that nobody has entered here. */
        internal fun ofTool(kind: String): PhaseOf? = tools[kind]?.let { PhaseOf(it.phase, Hands.BOTH) }

        /** Nothing for a kind of event that nobody has entered here. */
        internal fun ofEvent(kind: String): PhaseOf? = event(kind)?.let { PhaseOf(it.phase, Hands.BOTH) }

        private fun event(kind: String): Part? = events[kind] ?: events[kind.substringBefore('.')]

        private fun story(episode: Int): Part = stories.last { (from, _) -> from <= maxOf(episode, FIRST) }.second

        private fun EpisodePack.part(operation: Int): Part =
            when (val op = ops.getOrNull(operation)) {
                is Op.Ask -> question(op.interaction)
                is Op.Say -> op.part()
                is Op.Sys -> event(op.event.kind) ?: Part.CHAT
                is Op.Narrate, is Op.Scene -> Part.SCENES
                is Op.Grant -> Part.PROOF
                is Op.Page -> Part.PAPERS
                is Op.Lock -> Part.NOTICES
                is Op.Enter, is Op.Hold, is Op.Jump, is Op.JumpUnless, null -> Part.TIME
            }

        private fun Op.Say.part(): Part = if (body is Body.Text) Part.CHAT else Part.ATTACHMENTS

        private fun EpisodePack.question(index: Int): Part {
            val asked = interactions.getOrNull(index) ?: return Part.PROOF
            return when (asked.present) {
                Presentation.CARD, Presentation.PROOF -> Part.PROOF
                Presentation.REPLY -> Part.REPLIES
                Presentation.TOOL -> tools[asked.tool] ?: Part.PROOF
                Presentation.ACTION, Presentation.DIALOG -> Part.ACTIONS
            }
        }

        private const val FIRST = 1
        private const val SECOND_THREE = 4
        private const val THIRD_THREE = 7
        private const val FOURTH_THREE = 10
        private const val LAST = 13

        /** From which episode on a phase brings the final story in. */
        private val stories =
            listOf(
                FIRST to Part.STORY_1_TO_3,
                SECOND_THREE to Part.STORY_4_TO_6,
                THIRD_THREE to Part.STORY_7_TO_9,
                FOURTH_THREE to Part.STORY_10_TO_12,
                LAST to Part.STORY_TO_THE_END,
            )

        /** One line for each kind of tool the engine knows. */
        private val tools =
            mapOf(
                "bench" to Part.SOUND,
                "case" to Part.CASE,
                "chain" to Part.HEARING,
                "channel" to Part.WATCHERS,
                "clock" to Part.SEARCH,
                "compare" to Part.PAPERS,
                "cross" to Part.PAPERS,
                "devices" to Part.WATCHERS,
                "envelope" to Part.CASE,
                "exhibit" to Part.HEARING,
                "field" to Part.FIELD,
                "film" to Part.CAMERAS,
                "leak" to Part.LEDGERS,
                "night" to Part.CASE,
                "objection" to Part.HEARING,
                "place" to Part.PLACES,
                "plea" to Part.HEARING,
                "search" to Part.SEARCH,
                "statement" to Part.STATEMENT,
                "timeline" to Part.TIMELINE,
                "unlock" to Part.SEIZED,
            )

        /** A whole kind, or everything that begins alike. Whatever the story learns to say adds its line here. */
        private val events =
            mapOf(
                "app" to Part.NOTICES,
                "banners" to Part.NOTICES,
                "call" to Part.CALLS,
                "card" to Part.PAPERS,
                "contact" to Part.CHAT_LIST,
                "draft" to Part.TIME,
                "email" to Part.NOTICES,
                "fact" to Part.LEDGERS,
                "group" to Part.CHAT,
                "ledger" to Part.PAPERS,
                "msg" to Part.CHAT,
                "msg.media" to Part.ATTACHMENTS,
                "perm" to Part.ACTIONS,
                "phone" to Part.PHONES,
                "presence" to Part.CHAT_LIST,
                "recorder" to Part.RECORDER,
                "reminder" to Part.NOTICES,
                "ride" to Part.ATTACHMENTS,
                "seal" to Part.CASE,
                "thing" to Part.LEDGERS,
                "typing" to Part.TIME,
                "watch" to Part.WATCHERS,
            )
    }
}

/** The phases that built something a player meets, and what it is. */
@Suppress("MagicNumber") // The numbers are the plan's names for its phases and stand nowhere else.
private enum class Part(
    val phase: Int,
    val shown: String,
) {
    TIME(9, "Time, typing and silence"),
    SAVES(10, "Saves and updates"),
    NOTICES(15, "Lock screen and notifications"),
    CHAT_LIST(16, "The list of chats and who is there"),
    CHAT(17, "The conversation"),
    REPLIES(18, "Sending a reply"),
    ATTACHMENTS(19, "Photographs, voice notes and documents"),
    PROOF(20, "Choices and proof"),
    SEARCH(21, "Search, files and the clock"),
    PAPERS(22, "Compare, cross-examine, the day page"),
    ACTIONS(26, "Answers by doing something"),
    RECORDER(27, "The recorder"),
    CALLS(28, "Calls"),
    SCENES(30, "Scenes away from the phone"),
    PHONES(52, "Several phones in turn"),
    WATCHERS(53, "Channels and who reads them"),
    CAMERAS(54, "Camera walls and film"),
    STORY_1_TO_3(55, "The story of episodes 1 to 3"),
    SEIZED(58, "Picture details and a seized phone"),
    STORY_4_TO_6(60, "The story of episodes 4 to 6"),
    LEDGERS(61, "Who knows, who touched, who watched"),
    SOUND(62, "The sound bench"),
    FIELD(65, "Orders and scenes out there"),
    STORY_7_TO_9(66, "The story of episodes 7 to 9"),
    TIMELINE(67, "The time line"),
    PLACES(68, "Places to turn and look into"),
    STORY_10_TO_12(69, "The story of episodes 10 to 12"),
    HEARING(70, "Hearings and exhibits"),
    STATEMENT(71, "Statements he puts together and signs"),
    CASE(72, "The case and its grounds"),
    STORY_TO_THE_END(74, "The story from episode 13 to the end"),
}
