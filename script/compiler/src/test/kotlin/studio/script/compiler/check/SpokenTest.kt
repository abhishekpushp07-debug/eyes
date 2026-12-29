package studio.script.compiler.check

import studio.script.compiler.SmallTitle
import kotlin.test.Test
import kotlin.test.assertEquals

/** What is said to a face is known to those who stood there, and to nobody else on earth. */
internal class SpokenTest {
    private val door = "* At the laundry door · Tove comes out before the steam does"

    private fun evening(
        door: String,
        quoting: String,
    ) = """
        @ Tove
        09:00 Tove: Where do I find the key?
        ? Tell Tove where the spare key is.
        - [ok] Write it here => {TYPED}
        - [ok] Tell her at the laundry door => Twelve minutes there. {SAID}
        % IF TYPED | She has it in a second
        09:05 ME: The spare key is under the third pot. The dead lemon tree.
        % END
        % IF SAID | Off the phone
        $door
        * You say it into her ear. "The spare key is under the third pot. The dead lemon tree."
        % END
        @ $quoting
        10:00 $quoting: "Under the third pot. The dead lemon tree", was it not?
        """.trimIndent()

    /** What the check says of the one line that quotes. Null when it says nothing. */
    private fun finding(
        quoting: String,
        door: String = this.door,
        watch: String = "",
    ): String? {
        val script = evening(door, quoting)
        val books = if (watch.isEmpty()) emptyArray() else arrayOf("watch" to watch)
        val found = SmallTitle(script).with(*books).problems.filter { it.code == WatchCodes.QUOTE }
        val line = script.lines().indexOfFirst { "was it not" in it } + FIRST_LINE
        assertEquals(found.map<_, Int?> { line }, found.map { it.ref?.line })
        return found
            .singleOrNull()
            ?.message
            ?.substringBefore(". ")
            ?.substringAfterLast("have reached ")
    }

    @Test
    fun aRepetitionBySomebodyWhoWasNotThereIsAnError() {
        assertEquals("'rask' not by then", finding("Rask"))
        assertEquals(null, finding("Tove"), "she has it on both ways")
    }

    @Test
    fun whoeverStandsByHasHeardIt() {
        assertEquals("'rask' not if -SAID", finding("Rask", door = "$door\n* Rask holds the door for her"))
    }

    /** The whole phase in one line: only the way that leaves no trace keeps the key from him. */
    @Test
    fun whoeverReadsAlongHasTheTypedKeyAndNeverTheSpokenOne() {
        val laptop = "[[watch]]\nid = 'laptop'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']"
        assertEquals("'rask' not if SAID", finding("Rask", watch = laptop))
    }

    private companion object {
        /** The heading of the episode is line 1. */
        const val FIRST_LINE = 2
    }
}
