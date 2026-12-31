package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What counts as being in his hands when the table asks: a line of a paper, a message, a conversation of the past. */
internal class RoadPapersTest : RoadRig() {
    /** With the wrong letter in his hand he loses, but he goes on. And a table that closes by itself holds nobody. */
    @Test
    fun whoeverCanGoOnDoesNotStandStill() {
        val table = "? What do you show?\n- [ok] The receipt => Nell reads it twice.\n- [x] The letter => Nell waits."
        val either = branch(RECEIPT, LETTER)
        problems(
            either,
            TWO_ANSWERS,
            "resolve = \"commit\"",
            table,
        ).isMissed(Severity.WARNING, "The scene is lost there")
        val one = branch("$RECEIPT\n$LETTER")
        problems(one, TWO_ANSWERS, OPTIONAL, table).isMissed(Severity.WARNING, "The scene is lost there")
        problems(one, TWO_ANSWERS, "resolve = \"commit\"", table).isMissed(Severity.ERROR, "he stands still for good")
    }

    /** A line is there with its paper, and somebody else's same words are not hers. */
    @Test
    fun aLineComesWithItsPaperAndAMessageWithItsChat() {
        val doc = "[[doc]]\nid = \"list\"\ntemplate = \"typed\"\npages = [\"One line\"]\n\n[sittings.first]"
        val list =
            file(
                "P01",
                id = "list",
            ).replace("old-chat", "document").replace("thread = \"old\"", "doc = \"list\"")
        val line = "'against(shut, line(list, 1))'"
        problems(
            branch(RECEIPT),
            line,
            RETRY,
            files = list,
            more = doc,
        ).isMissed(Severity.ERROR, "file(list) comes only on")
        assertEquals(emptyList(), problems(RECEIPT, line, RETRY, files = list, more = doc))
        val key = "10:03 Nell: I had the key."
        val his = "@ Kit\n10:04 Kit: I had the key.\n@ Nell\n10:05 Nell: So."
        val message = "'against(shut, message(nell, \"I had the key\"))'"
        problems(
            "$RECEIPT\n${branch(key)}\n$his",
            message,
            RETRY,
        ).isMissed(Severity.ERROR, "comes only on the road KNOWN")
    }

    /** Words marked in a message come with it. */
    @Test
    fun markedWordsComeWithTheirMessage() {
        val words = "'against(shut, phrase(message(nell, \"I had the key\"), \"the key\"))'"
        val key = "10:02 Nell: I had the key."
        problems("$RECEIPT\n${branch(key)}", words, RETRY).isMissed(Severity.ERROR, "comes only on the road KNOWN")
        assertEquals(emptyList(), problems("$RECEIPT\n$key", words, RETRY))
    }

    /** The table itself stands in the branch in which the paper came. Nobody on the other road is ever asked. */
    @Test
    fun aTableInTheBranchOfItsPaperMissesNobody() {
        val inside = "$TABLE\n% END"
        val asks = "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits."
        assertEquals(emptyList(), problems("$asks\n% IF KNOWN | He has it\n$RECEIPT", resolve = RETRY, table = inside))
        val later = "$asks\n% IF KNOWN | He has it\n$RECEIPT\n% END"
        assertEquals(emptyList(), problems(later, resolve = RETRY, table = "% IF KNOWN | Again\n$inside"))
        val other = problems(later, resolve = RETRY, table = "% IF -KNOWN | He has not\n$inside").single()
        assertContains(other.message, "no road brings it to the player in time")
    }

    /** Nobody says it this evening: it stands in a conversation of the past, and he reads that when its file opens. */
    @Test
    fun aLineOfAnOldChatIsThereOnceItsFileOpens() {
        fun asked(
            papers: String,
            vararg files: String,
            resolve: String = RETRY,
        ) = problems("$OLD\n$papers", OLD_LINE, resolve, files = files.joinToString("\n"))

        asked(branch(RECEIPT), file("P01")).isMissed(
            Severity.ERROR,
            "message(old, \"The key was mine.\") comes only on the road KNOWN",
            "he stands still for good",
        )
        asked(branch(RECEIPT), file("P01"), resolve = OPTIONAL).isMissed(Severity.WARNING, "The scene is lost there")
        assertEquals(emptyList(), asked(RECEIPT, file("P01")))
        assertEquals(emptyList(), asked(RECEIPT, file("always")))
        val both = asked(branch(RECEIPT, LETTER), file("P01"), file("P02", id = "copy"))
        assertEquals(emptyList(), both, "Each road opens a file of its own, and both hold the same conversation")
        assertEquals(emptyList(), asked(branch(RECEIPT), file("P01"), file("always", id = "copy")))
    }

    @Test
    fun aLineOfAnOldChatThatNoFileOpensNeverReachesHim() {
        val lost = problems("$OLD\n$RECEIPT", OLD_LINE, RETRY).single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to Severity.ERROR, lost.code to lost.severity)
        assertContains(lost.message, "asks for message(old, \"The key was mine.\"), and no road brings it")
        assertContains(lost.message, "thread = \"old\"")
        val late = "$TABLE\n? Yet?\n- [ok] Now => Kit nods.\n$RECEIPT"
        val after = problems(OLD, OLD_LINE, RETRY, late, files = file("P01")).single()
        assertContains(after.message, "no road brings it to the player in time")
    }

    /** The whole conversation of the past is laid down like one line of it, and so are a few words that he has marked in it. */
    @Test
    fun anOldChatAsAWholeComesWithItsFile() {
        for (paper in listOf("thread(old)", "phrase(message(old, \"The key\"), \"was mine\")")) {
            fun asked(
                papers: String,
                files: String,
            ) = problems("$OLD\n$papers", "'against(shut, $paper)'", RETRY, files = files)
            assertEquals(emptyList(), asked(RECEIPT, file("P01")), paper)
            assertEquals(emptyList(), asked(branch(RECEIPT), file("always")), paper)
            asked(branch(RECEIPT), file("P01")).isMissed(Severity.ERROR, "comes only on the road KNOWN")
            assertContains(
                asked(RECEIPT, "").single().message,
                "no road brings it to the player in time",
                message = paper,
            )
        }
    }

    /** One of three proofs is a line of the past. The other two are enough, and with only one of them he has nothing. */
    @Test
    fun anOldChatIsOneProofOfAChain() {
        val chain = "'chain(shut, 2, pin(P02), message(old, \"The key\"))'"

        fun asked(papers: String) = problems("$OLD\n$papers", chain, RETRY, tool = "chain", files = file("P01"))
        assertEquals(emptyList(), asked("$RECEIPT\n$LETTER"))
        asked("$LETTER\n${branch(RECEIPT)}").isMissed(Severity.ERROR, "comes only on the road KNOWN")
    }
}
