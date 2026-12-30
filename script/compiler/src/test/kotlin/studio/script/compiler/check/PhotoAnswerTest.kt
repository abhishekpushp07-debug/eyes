package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.book.SmallTitle
import studio.script.compiler.emit.Emitter
import kotlin.test.Test
import kotlin.test.assertEquals

/** An action hears that he reads the panel of a photo. A paper has none, so there the story would wait for good. */
internal class PhotoAnswerTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anActionHearsOfAPhotoAndOfNoPaper() {
        val photos = listOf("file(gate)", "details(file(gate))", "file(lamp)", "details( file( lamp ) )")
        assertEquals(photos + INSIDE, taken(ACTION))
        val paper =
            "No hand can give file(..) to an action yet, so ask it with tool = \"search\" for line(..) or row(..). " +
                "An action hears file(..) of a photo that a chat or the gallery shows, by the name of its picture"
        for ((release, severity) in LEVELS) {
            assertEquals(listOf(severity to paper), said(ACTION, "file(keys)", release))
        }
    }

    /** What stands in the panel is an answer there, and the photo itself is not. */
    @Test
    fun aSearchTakesNeitherYet() {
        assertEquals(INSIDE, taken(SEARCH))
        val photo =
            "No hand can give file(..) of a photo to a search yet, so ask it with present = \"action\", " +
                "or write detail(..), one line of its panel"
        for ((release, severity) in LEVELS) {
            assertEquals(listOf(severity to photo), said(SEARCH, "file(gate)", release))
        }
    }

    /** What a release lets through, and a draft is told nothing of either. */
    private fun taken(ask: String): List<String> {
        val (told, taken) = FORMS.partition { said(ask, it, release = true).isNotEmpty() }
        assertEquals(told, FORMS.filter { said(ask, it, release = false).isNotEmpty() })
        return taken
    }

    private fun said(
        ask: String,
        right: String,
        release: Boolean,
    ): List<Pair<Severity, String>> {
        val other = if (ask == ACTION) "thread(nell)" else "line(keys, 1)"
        val binding = "$THINGS\n$ask\n${option("At eight", right)}${option("At nine", other)}"
        val title = SmallTitle(temp.newFolder().toPath(), listOf(STORY), listOf(binding), files = FILES, patterns = APP)
        val options = CompileOptions(release = release)
        val problems = Emitter.emit(title.source, temp.newFolder().toPath(), options).problemsOrEmpty()
        assertEquals(emptyList(), problems.filter { "malformed" in it.message || "Unknown" in it.message }, right)
        return problems.filter { it.message.startsWith("No hand can give") }.map { it.severity to it.message }
    }

    private companion object {
        val LEVELS = listOf(false to Severity.WARNING, true to Severity.ERROR)

        /** What stands on a page he hands in there, however he is asked. */
        val INSIDE = listOf("line(keys, 2)", "detail(gate, made)")

        /** The gate came in a message, the lamp lies in the gallery, and the door is a scan of the gate under another name. */
        val FORMS =
            listOf(
                "file(gate)",
                "details(file(gate))",
                "file(lamp)",
                "details( file( lamp ) )",
                "file(keys)",
                "details(file(keys))",
                "file(door)",
                "details(file(door))",
                "details(message(nell, \"Look at\"))",
            ) + INSIDE
        const val AT = "[[choice]]\nat = \"FIND · When\"\nresolve = \"retry\""
        const val ACTION = "$AT\npresent = \"action\""
        const val SEARCH = "$AT\npresent = \"tool\"\ntool = \"search\""
        const val APP = "\n[[apps]]\nid = \"photos\"\nkind = \"photos\"\nlabel = \"Photos\"\n"
        val STORY =
            """
            = EP 1 | Night | 3 Mar 2031 | The desk is closed and the lamp is on.
            @ Nell
            10:00 Nell: Look at my gate. [photo]
            ? FIND · When was it made?
            - [ok] At eight => Right.
            - [x] At nine => No.
            ! Done
            """
        const val THINGS =
            "[[doc]]\nid = \"keys\"\ntemplate = \"typed\"\npages = [\"One key: Kit.\\nTwo keys: Nell.\"]\n" +
                "[[photo]]\nasset = \"lamp\"\nmade = \"2 Mar 2031, 08.02\"\n" +
                "[[art]]\nat = 'message(nell, \"Look at\")'\nassets = [\"gate\"]\naspect = \"4:3\"\nalt = \"A gate.\""
        val FILES =
            "[[folder]]\nid = \"shed\"\nname = \"Shed\"\n" + file("keys", "document", "doc", "keys") +
                listOf("gate" to "gate", "lamp" to "lamp", "door" to "gate").joinToString("") { (id, picture) ->
                    file(id, "image", "image", picture)
                }

        fun file(
            id: String,
            kind: String,
            key: String,
            value: String,
        ) = "[[file]]\nid = \"$id\"\nfolder = \"shed\"\nname = \"$id\"\nkind = \"$kind\"\ndate = \"3 Mar 2031\"\n" +
            "$key = \"$value\"\nvisibleFrom = \"always\"\n"

        fun option(
            label: String,
            target: String,
        ) = "[[choice.option]]\nat = \"$label\"\ntargets = ['$target']\n"
    }
}
