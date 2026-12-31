package studio.script.compiler.check

import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.bind.story.ExamTitle
import studio.script.compiler.bind.story.ExamTitle.Refusal
import studio.script.compiler.bind.story.PHONES
import studio.script.compiler.bind.story.errors
import kotlin.test.assertEquals

@Suppress("MagicNumber")
class ExamCheckTest {
    private val good = ExamTitle()

    private fun assertRefused(
        title: ExamTitle,
        line: String,
        text: String,
    ) = assertEquals(Refusal(line, text), title.refusal())

    /** The glass comes with the examination: without one the phone would stand open while a question asks for its code. */
    @Test
    fun `a locked phone is an examined phone`() {
        val exam = good.bind.substringAfter("[[exam]]").substringBefore("[[lock]]")
        val open = good.bind.replace("[[exam]]$exam", "").replace("onTimeout = true\n", "")
        assertRefused(
            good.copy(bind = open),
            "[[lock]]",
            "[[lock]] phone found stands open for want of an [[exam]], add one with phone = \"found\"",
        )
    }

    @Test
    fun `the phone must be known, and somebody must hand it to the player`() {
        fun phone(id: String) = good.bind("[[exam]]\nphone = \"found\"", "[[exam]]\nphone = \"$id\"")
        assertRefused(phone("lost"), ROW, "$ROW phone = \"lost\" is unknown, write one of mine, found")
        val spare = PHONES + SPARE
        assertRefused(
            phone("spare").copy(files = good.files + ("book/phones.toml" to spare)),
            ROW,
            "$ROW phone = \"spare\" never lies in the player's hand in this episode",
        )
        assertRefused(
            good.script("PHONE: Desk", "PHONE: Kit"),
            ROW,
            "$ROW phone = \"found\" is in the hand of its own owner, kit",
        )
    }

    @Test
    fun `two rows for one phone are one too many`() {
        val twice = good.bind("[[lock]]", "$ROW\nphone = \"found\"\n\n[[lock]]")
        assertRefused(twice, ROW, "$ROW phone found has an examination already, keep one row")
    }

    /** The way through needs one conversation and one paper: three minutes and two. */
    @Test
    fun `whoever knows the way still has the time for as many detours`() {
        ExamTitle.assertGood(lasting(10))
        assertRefused(lasting(9), ROW, "$ROW minutes = 9, but the right answers alone need 5, give 10 or more")
        val again = "11:01 ME: It was not hers.\n# PHONE: Desk\n@ Kit and Nell\n11:02 Nell: Bye.\n"
        val twice = lasting(9).script("11:01 ME: It was not hers.\n", again)
        assertRefused(twice, ROW, "$ROW minutes = 9, but the right answers alone need 5, give 10 or more")
    }

    /** He comes back to the phone and finds a full purse. The visit that wants more decides, whichever comes first. */
    @Test
    fun `the visit that wants the most has to fit into the purse`() {
        val glance = "# PHONE: Desk\n@ Kit and Nell\n10:01 Nell: Not now.\n# PHONE: Ash\n@ Nell\n"
        val twice = lasting(9).script("10:01 Nell: The bag", "${glance}10:01 Nell: The bag")
        assertRefused(twice, ROW, "$ROW minutes = 9, but the right answers alone need 5, give 10 or more")
    }

    /** Two answers are right, and nobody knows which one he looks for. So the dearer one is counted. */
    @Test
    fun `of two right answers the dearer one has to fit`() {
        val cheap = "[[choice.option]]\nat = \"The list\"\ntargets = ['file(cars)']\n"
        val two =
            good
                .script("- [ok] Nell does", "- [ok] The list does => It says so.\n- [ok] Nell does")
                .bind("[[choice.option]]\nat = \"Nell\"", "$cheap[[choice.option]]\nat = \"Nell\"")
        ExamTitle.assertGood(lasting(10, two))
        assertRefused(lasting(9, two), ROW, "$ROW minutes = 9, but the right answers alone need 5, give 10 or more")
    }

    /** The conversation gives the answer, and so does the paper that he needs anyway. Whoever has one of them has answered. */
    @Test
    fun `an answer that one of two things gives costs one of them`() {
        fun asks(target: String) = good.bind("[$SAID]", "[$target]")
        for (either in listOf("$SAID, 'file(cars)'", "'set(1 of ${SAID.trim('\'')}, file(cars))'")) {
            ExamTitle.assertGood(lasting(4, asks(either)))
            val text = "$ROW minutes = 3, but the right answers alone need 2, give 4 or more"
            assertRefused(lasting(3, asks(either)), ROW, text)
        }
        val both = asks("'set(${SAID.trim('\'')}, file(cars))'")
        assertRefused(lasting(9, both), ROW, "$ROW minutes = 9, but the right answers alone need 5, give 10 or more")
    }

    private fun lasting(
        minutes: Int,
        title: ExamTitle = good,
    ) = title.bind(" 16", " $minutes").bind("minutes = 4", "minutes = $minutes")

    @Test
    fun `a paper that two answers need is paid once`() {
        val twice = good.bind("['message(found-both, 10.02, \"Where\")']", "['file(cars)']")

        ExamTitle.assertGood(lasting(4, twice))
        assertRefused(lasting(3, twice), ROW, "$ROW minutes = 3, but the right answers alone need 2, give 4 or more")
    }

    @Test
    fun `a question that waits needs an answer for the end`() {
        val open = good.bind("$LEAVE\nonTimeout = true\n\n[[choice]]", "$LEAVE\n\n[[choice]]")
        val text = "$ROW after 16 minutes phone found is taken away and nobody can answer this"
        assertRefused(open, "? Who asks for the car?", "$text, give one option onTimeout = true")
        ExamTitle.assertGood(
            open
                .bind(
                    "minutes = 16\n",
                    "",
                ).bind(
                    "\n[[choice.option]]\nat = \"Give it\"\nonTimeout = true",
                    "",
                ).bind("$LEAVE\nonTimeout = true", LEAVE),
        )
        ExamTitle.assertGood(open.bind(WHO, "$WHO\nresolve = \"optional\""))
    }

    @Test
    fun `nobody replies or acts on a phone that is examined`() {
        for (present in listOf("reply", "action")) {
            assertRefused(
                good.bind(WHO, "$WHO\npresent = \"$present\""),
                "? Who asks for the car?",
                "$ROW nobody can answer or act on phone found while it is examined, " +
                    "ask with present = \"card\" or hand it back first",
            )
        }
    }

    @Test
    fun `nobody writes on a phone that is examined`() {
        val line = "10:04 ME: Hello?"
        assertRefused(
            good.script("? What stands", "$line\n? What stands"),
            line,
            "$ROW nobody can write on phone found while it is examined, hand it back before this message",
        )
        val first = "# PHONE: Desk\n@ Kit and Nell\n09:58 ME: Hello?\n# PHONE: Ash\n@ Nell\n10:00"
        assertRefused(
            good.script("@ Nell\n10:00", first),
            "09:58 ME: Hello?",
            "$ROW nobody can write on phone found while it is examined, hand it back before this message",
        )
        ExamTitle.assertGood(good.script("? What stands", "02 May 2031 ME: Hello?\n? What stands"))
        // Its owner has set it for this minute. It goes by itself, and nobody touches the glass.
        val set = "[[later]]\nat = 'message(found-both, \"Hello\")'\nset = \"09:00\"\n[[doc]]"
        ExamTitle.assertGood(good.script("? What stands", "$line\n? What stands").bind("[[doc]]", set))
    }

    /**
     * An option for the end without a deadline comes only when an empty purse ends a visit. Everywhere else the writer
     * reads what he always read, also in a title that has never heard of phones.
     */
    @Test
    fun `an option for the end needs a deadline or an examination with minutes`() {
        val asked = good.script("! 11:05", "$SLEEP! 11:05").bind("[[doc]]", "$SLEEPLESS[[doc]]")
        val hello = "= EP 1 | One | 9 May 2031 | Two.\n@ Nell\n10:00 Nell: Hello.\n"
        val plain = ExamTitle("$hello$SLEEP! 11:05 · Chats · Bye.\n", SLEEPLESS, emptyMap())
        for (title in listOf(asked, plain)) {
            assertRefused(title, "[[choice]]", "onTimeout needs one option and a deadline")
            assertEquals(
                ProblemCode.BIND_INVALID,
                title
                    .compile()
                    .errors
                    .single()
                    .code,
            )
            ExamTitle.assertGood(title.bind("at = \"Does\"", "at = \"Does\"\nresolve = \"commit\"\ndeadline = 10"))
        }
    }

    private companion object {
        const val ROW = "[[exam]]"
        const val WHO = "at = \"Who asks\""
        const val SAID = "'message(found-both, 10.02, \"Where\")'"
        const val LEAVE = "at = \"Leave\""
        const val SLEEP = "? Does Nell sleep?\n- [ok] Yes => Good.\n- [x] Say nothing => Good.\n"
        const val SLEEPLESS = "[[choice]]\nat = \"Does\"\n[[choice.option]]\nat = \"Say nothing\"\nonTimeout = true\n"
        const val SPARE = "[[phone]]\nid = \"spare\"\nowner = \"nell\"\n"
    }
}
