package studio.script.compiler

import studio.kernel.Problem
import studio.script.model.ir.InteractionDef
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import java.nio.file.Path

/** A desk, a borrowed key and one question that asks for it in writing. */
internal object FormRoom {
    const val QUESTION: String = "Write it down."
    val STORY: String =
        """
        = EP 1 | One | 29 Feb 2028 | A borrowed key and a clerk who wants it in writing.
        * 09:58 · You are at Room One · two chairs
        @ Nell
        10:02 Nell: I closed at noon.
        * Kit: "Sit down, please."
        ? Write it down.
        - [x] A letter => Kit: "And what did you know?"
        - [ok] You sign => Kit nods.
        ? Is that all?
        - [ok] Yes => Kit writes.
        ! 10:09 · Chats · One new message.
        """.trimIndent()

    val PAPER: String =
        "paper = { id = \"first\", title = \"Statement\", by = \"ash\", head = [\"Taken at the desk\"] }"

    val FORM: String =
        """
        [statements.first]
        at = "Write it down."
        kind = "statement"
        pen = true
        $PAPER
        rules = [{ needs = "day", why = "Which day was it?" }]
        clauses = [
          { id = "tuesday", slot = "day", text = "On Tuesday I had the key.", says = ["day"] },
          { id = "monday", slot = "day", text = "On Monday I had the key.", says = ["day", "early"] },
          { id = "knew", text = "I knew the box was empty.", says = ["knew"] },
        ]
        """.trimIndent()

    val REPLY: String =
        """
        [statements.first]
        at = "Write it down."
        kind = "reply"
        words = 2
        clauses = [
          { id = "not", text = "Not" },
          { id = "me", text = "me", says = ["knew"] },
          { id = "nell", text = "Nell" },
        ]
        """.trimIndent()

    /** The pages that get the two answers. */
    fun answers(
        letter: String = "clauses(bars(knew))",
        signed: String = "clauses()",
    ): String =
        """
        [[choice]]
        at = "$QUESTION"
        resolve = "retry"
        [[choice.option]]
        at = "A letter"
        targets = ['$letter']
        [[choice.option]]
        at = "You sign"
        targets = ['$signed']

        """.trimIndent()

    fun of(
        folder: Path,
        form: String = FORM,
        answers: String = answers(),
        story: String = STORY,
    ): Room = Room.of(folder, story, answers + form)
}

internal val Room.forms: Map<String, Statement> get() = Clauses.TABLE.of(pack).orEmpty()

internal val Room.writing: InteractionDef get() = pack.interactions.first()

internal fun Room.faults(): String = problems.joinToString("\n", transform = Problem::message)
