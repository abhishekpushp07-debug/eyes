package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A sitting with one table, the papers that come to him before it, and one thing changed at a time. */
internal abstract class RoadRig {
    @get:Rule
    val temp = TemporaryFolder()

    @Suppress("LongParameterList") // One for each thing that a scene can change.
    protected fun problems(
        papers: String,
        targets: String = "'against(shut, pin(P01))'",
        resolve: String = OPTIONAL,
        table: String = TABLE,
        tool: String = "exhibit",
        files: String = "",
        more: String = "[sittings.first]",
        said: String = CLAIMED,
        changes: List<Pair<String, String>> = emptyList(),
        release: Boolean = false,
    ): List<Problem> {
        val known = if ("P02" in papers) BINDING else BINDING.replace(", P02 = \"caller\"", "")
        val asked =
            known
                .replace(
                    "[sittings.first]",
                    more,
                ).replace("RESOLVE", resolve)
                .replace("TARGETS", targets)
                .replace("exhibit", tool)
        val voices = if (tool == "chain") asked.replace("\"chain\" }", "\"chain\", voices = 2 }") else asked
        for ((old) in changes) assertContains(voices, old)
        val binding = changes.fold(voices) { text, (old, new) -> text.replace(old, new) }
        val story = STORY.replace("PAPERS", papers).replace(CLAIMED, said).replace("TABLE", table)
        val folder = temp.newFolder()
        if (files.isNotEmpty()) folder.resolve("files.toml").writeText("$FOLDER\n$files")
        val room = Room.of(folder.toPath(), story, binding)
        return if (release) room.released.filter { it.code in ANSWERS } else room.problems
    }

    /** One word about the road on which he said no. */
    protected fun List<Problem>.isMissed(
        severity: Severity,
        vararg words: String,
    ) {
        val problem = assertNotNull(singleOrNull(), "$size: ${joinToString { it.message }}")
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to severity, problem.code to problem.severity)
        val road = "On IF -KNOWN he comes to \"What do you show?\" without anything that is right there"
        for (some in words.toList() + road) assertContains(problem.message, some)
    }

    protected companion object {
        /** What a release asks about an answer that he may not have. */
        val ANSWERS = setOf(ProblemCode.STORY_ANSWER_ABSENT, ProblemCode.STORY_ANSWER_UNCHECKED)
        const val LEAST = 10
        const val MOST = 40
        const val OLD = "@ Old chat\n27 Feb 2028 Nell: The key was mine.\n@ Nell\n10:03 Nell: So."
        const val OLD_LINE = "'against(shut, message(old, \"The key\"))'"
        const val FOLDER = "[[folder]]\nid = \"papers\"\nname = \"Papers\""

        fun file(
            opens: String,
            id: String = "past",
        ): String {
            val named = "id = \"$id\"\nfolder = \"papers\"\nname = \"$id\"\nkind = \"old-chat\""
            return "[[file]]\n$named\ndate = \"27 Feb 2028\"\nthread = \"old\"\nvisibleFrom = \"$opens\""
        }

        /** The sentence that every paper here is laid against. */
        const val CLAIMED = "10:06 Nell: I closed at noon."
        const val RECEIPT = "+ P01 | Receipt | Stamped at noon."
        const val LETTER = "+ P02 | Letter | Dated on the day."
        const val OPTIONAL = "resolve = \"optional\"\nuntil = 'event(\"Kit: \"Go on\")'"
        const val RETRY = "resolve = \"retry\""
        const val TABLE =
            "? What do you show?\n- [ok] The receipt => Nell reads it twice.\n- [x] Nothing => Nell waits."
        const val TWO_ANSWERS =
            "'against(shut, pin(P01))']\n[[choice.option]]\nat = \"The letter\"\ntargets = ['against(shut, pin(P02))'"

        /** [known] for whoever said yes, [other] for whoever said no. The first line of the branch is line 8. */
        fun branch(
            known: String,
            other: String? = null,
        ): String =
            "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits.\n" +
                "% IF KNOWN | He has it\n$known\n% END" +
                other?.let { "\n% IF -KNOWN | He has the other\n$it\n% END" }.orEmpty()

        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            @ Nell
            * 10:02 · The door opens
            PAPERS
            * All rise
            $CLAIMED
            TABLE
            ? Do you wait?
            - [ok] Yes => Kit looks at the clock.
            * 10:08 · Kit: "Go on."
            ? Is that all?
            - [ok] Yes => Kit nods.
            * The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val BINDING =
            """
            [[choice]]
            at = "What do you show?"
            tool = "exhibit"
            present = "tool"
            RESOLVE
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "I closed")'
            [[choice.option]]
            at = "The receipt"
            targets = [TARGETS]

            [sittings.first]
            kind = "hearing"
            name = "First"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            voices = { P01 = "kit", P02 = "caller" }
            seats = [
              { who = "kit", role = "Chair", side = "bench" },
              { who = "nell", role = "Witness", side = "witness" },
            ]
            degrees = [{ id = "open", words = "Put off." }]
            floors = []
            moves = [
              { at = "What do you show?", kind = "exhibit" },
            ]
            """.trimIndent()
    }
}
