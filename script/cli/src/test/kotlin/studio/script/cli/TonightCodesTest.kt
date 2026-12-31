package studio.script.cli

import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.Fits
import studio.script.cli.story.MovePage
import studio.script.cli.story.Moved
import studio.script.cli.story.Questions
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** "It can be played tonight" is a promise. Every code of the compiler has said here whether it takes the promise away. */
@Suppress("MagicNumber")
class TonightCodesTest {
    /** On some road he comes to a question that keeps him there. */
    private val stuck =
        listOf(
            ProblemCode.STORY_ANSWER_ABSENT,
            ProblemCode.STORY_ANSWER_CHANGED,
            ProblemCode.STORY_WATCH_UNFAIR,
            ProblemCode.STORY_LEAK_UNFAIR,
            ProblemCode.STORY_PAPER_NO_GROUND,
            ProblemCode.BIND_TIMELINE_NO_ANSWER,
        ).map { it.name }

    /** They say how a file is written, packed or saved. None of them knows a road. */
    private val files = listOf("ID_", "IO_", "PARSE_", "PACK_", "SAVE_", "ENGINE_", "ASSET_")

    /** They speak of the story, and still he gets on. ANSWER_UNCHECKED is not known, and the robot plays the evening. */
    private val plays =
        mapOf(
            "SEMANTIC_" to
                """
                PIN_UNDEFINED CLOCK_BACK BRANCH_UNSATISFIABLE DUPLICATE_ID CAST_ME DUPLICATE_ALIAS CONTACT_NAME
                TYPING_RANGE THREAD_PREFIX_UNKNOWN PATTERN_INVALID METER_RANGE APP_UNKNOWN TOKEN_UNKNOWN
                BATTERY_RANGE PACING_RANGE CONTACT_UNKNOWN TOOL_EMPTY EPISODE_SEQUENCE SCRIPT_MISSING
                SCRIPT_UNLISTED LEXICON_KEY_UNKNOWN EMOJI_VERSION CONTEXT_LEAK THREAD_COLLISION
                THREAD_UNDECLARED SPEAKER_NOT_IN_THREAD SPEAKER_UNDECLARED MEDIA_TAG_UNKNOWN ART_UNBOUND
                VOICE_NO_TRANSCRIPT PIN_DUPLICATE FLAG_NEVER_SET BRANCH_FUTURE_FLAG BRANCH_SPLIT_CHOICE
                EPISODE_GAP PROOF_ANCHOR_MISSING PARTIAL_HAS_FLAG CARD_DUPLICATE CARD_GAP EPISODE_NO_ENDING
                CHOICE_NO_RIGHT
                """,
            "BIND_" to
                """
                DUPLICATE_KEY ANCHOR_AMBIGUOUS ANCHOR_NOT_FOUND INVALID OPTION_NOT_FOUND TARGET_SHARED
                PIN_SOURCE_UNREACHABLE REGION_BOUNDS REGION_OVERLAP HOLD_TOO_LONG DOCUMENT_MISMATCH
                SEED_THREAD_UNKNOWN SEED_INVALID INFO_PIN_MISMATCH FILE_TARGET_MISSING TARGET_NOT_IN_ARTIFACT
                COMPARE_ASPECT COMPARE_WRONG_IMAGE SEQUENCE_SHADOWED CLAIM_NOT_IN_SCRIPT CUE_UNKNOWN
                TABLE_UNKNOWN TABLE_INVALID TABLE_REFERENCE PHONE_INVALID PHONE_THREAD_SHARED WATCH_INVALID
                CLIP_INVALID WALL_INVALID ALBUM_INVALID PAPER_INVALID PAPER_UNKNOWN FACT_INVALID BENCH_INVALID
                SOCIAL_LINE SOCIAL_GONE STREAM_CUE EDIT_LINE LATER_LINE FIND_COUNT CALL_INVALID FIELD_INVALID
                TIMELINE_INVALID PLACE_INVALID SITTING_INVALID CLAUSE_INVALID CASE_INVALID ENDING_INVALID
                CREDITS_INVALID CHANNEL_INVALID
                """,
            "STORY_" to
                """
                RULE_FAILED NEED_OPEN FLAG_UNREAD NAME_CLASH DATE_CLASH PHONE_UNSURE PHONE_CLOCK PHONE_NOT_HELD
                SAME_MESSAGE_DIFFERS WATCHER_COULD_NOT_READ WATCHER_QUOTE FACT_BEFORE_KNOWN HELD_TWICE
                TWO_PLACES PAPER_FALSE_FIT PROOF_SAME_SOURCE RULE_UNREACHABLE THREAD_OPEN PASSAGE_UNENTERED
                NEED_PLANNED ENDING_NONE ENDING_SHARED ENDING_UNREACHED CHAPTER_UNNAMED CHAPTER_NUMBER
                CHAPTER_TWICE CHAPTER_GAP CHAPTER_SEALED SEAL_BROKEN CHAPTER_GONE NAME_ALIKE PHONE_OWNER
                TITLE_OPEN ROAD_CLOCK FILM_LONG ANSWER_UNCHECKED NOT_CHECKED
                """,
        ).flatMap { (kind, names) -> names.trim().split(Regex("\\s+")).map { kind + it } }

    private val codes = ProblemCode.entries.map { it.name }

    @Test
    fun everyCodeHasSaidWhetherHeCanAnswer() {
        val said = stuck + plays + codes.filter { code -> files.any(code::startsWith) }
        assertEquals(
            emptyList(),
            codes - said.toSet(),
            "Can he answer on every road? Then they belong to plays, or else to stuck",
        )
        assertEquals(emptyList(), said - codes.toSet(), "No such code")
        assertEquals(said.distinct(), said, "Said twice")
    }

    @Test
    fun noEveningIsPromisedOnWhichHeCannotAnswer() {
        for (code in codes) {
            val page = MovePage(noticed(code))
            assertEquals(code !in stuck, page.headline.startsWith("It can be played tonight."), code)
            assertContains(page.json(), "\"playable\": ${code !in stuck}", message = code)
        }
    }

    /** Where he can only guess, the writer reads that a release waits for her. */
    @Test
    fun theQuestionSaysThatAReleaseWaits() {
        val rows = Questions.rows.filterKeys { it in stuck }
        assertEquals(setOf("STORY_ANSWER_ABSENT", "STORY_ANSWER_CHANGED"), rows.keys)
        for ((code, row) in rows) {
            assertEquals(
                "He can only guess. A release waits until it is settled.",
                row.otherwise,
                code,
            )
        }
    }

    private fun noticed(code: String): Moved {
        val intake = Intake(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        return Moved(
            false,
            emptyList(),
            fits = Fits(intake, emptyList(), listOf(Doubt(code, SourceRef("e1.bind.toml", 1)))),
        )
    }
}
