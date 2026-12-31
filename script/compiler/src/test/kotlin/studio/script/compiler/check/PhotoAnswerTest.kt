package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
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

    /** A photo that a message brings only when he has answered is nowhere yet, and the story waits for good. */
    @Test
    fun aPhotoThatComesOnlyAfterTheQuestionIsNoHand() {
        val lamp = THINGS.replace("asset = \"lamp\"\n", "asset = \"lamp\"\nat = 'message(nell, \"Look at\")'\n")
        val panels = listOf("gate", "lamp").flatMap { listOf("file($it)", "details(file($it))") }
        val asked = panels.map { ACTION to it } + (SEARCH to "detail(lamp, made)")
        for ((ask, right) in asked) {
            val picture = if ("gate" in right) "gate" else "lamp"
            // The list of a search opens after some misses. An action has none, so there he never gets on.
            val past =
                if (ask ==
                    ACTION
                ) {
                    "nobody gets past this question"
                } else {
                    "this question can come before its answer"
                }
            val late = "On every road $past: the picture $picture comes later or not at all."
            for ((release, severity) in LEVELS) {
                assertEquals(emptyList(), told(ask, right, release).late(), right)
                val told =
                    told(ask, right, release, STORY.photoLast(), lamp).late().map {
                        it.first to
                            it.second.firstSentence()
                    }
                assertEquals(listOf(severity to late), told, right)
            }
        }
    }

    /** What always lay in his own gallery is there, also when he sends it to her only after he has been asked. */
    @Test
    fun aPhotoOfHisOwnIsThereBeforeHeSendsIt() {
        val sent =
            THINGS + THINGS.substring(THINGS.indexOf("[[art]]")).replace("Look at", "Take this").replace("gate", "lamp")
        val story = STORY.replace("! Done", "10:05 ME: Take this. [photo]\n            ! Done")
        for (right in listOf("file(lamp)", "details(file(lamp))")) {
            val told = told(ACTION, right, release = true, story, sent.replace("[[art]]", "\n[[art]]"))
            assertEquals(emptyList(), told.late() + told.hands(), right)
        }
    }

    /** What was thrown away lies in the bin for some days, and then nowhere. The tale begins on 3 March. */
    @Test
    fun whatTheBinHasThrownOutIsNowhere() {
        for ((day, there) in listOf("1 Mar 2031" to true, "2 Jan 2031" to false)) {
            val bin =
                THINGS.replace(
                    "made = \"2 Mar 2031, 08.02\"\n",
                    "made = \"1 Jan 2031, 08.02\"\ndeleted = \"$day, 09.00\"\n",
                )
            val told = told(ACTION, "file(lamp)", release = true, things = bin).late()
            assertEquals(there, told.isEmpty(), "$day $told")
        }
    }

    /** The chat alone opens the panel and does not tell the story of it yet. The gallery does, and it has every photo of a chat. */
    @Test
    fun withoutAGalleryAPanelWaits() {
        val waits =
            "No hand can give details(..) of a photo that only a chat shows to an action yet, " +
                "so write file(..) with its name, or give the title an app of kind = \"photos\""
        val sent = THINGS.substringBefore("[[photo]]") + THINGS.substring(THINGS.indexOf("[[art]]"))
        for ((release, severity) in LEVELS) {
            fun told(right: String) = told(ACTION, right, release, things = sent, apps = "").hands()
            assertEquals(listOf(severity to waits), told("details(file(gate))"))
            assertEquals(emptyList(), told("file(gate)"))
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
    ) = told(ask, right, release).hands()

    private fun List<Problem>.hands() = said { it.message.startsWith("No hand can give") }

    private fun List<Problem>.late() = said { it.message.startsWith("On every road ") }

    private fun String.firstSentence() = substringBefore(". ") + "."

    private fun List<Problem>.said(which: (Problem) -> Boolean) = filter(which).map { it.severity to it.message }

    @Suppress("LongParameterList") // The last three have a default.
    private fun told(
        ask: String,
        right: String,
        release: Boolean,
        story: String = STORY,
        things: String = THINGS,
        apps: String = APP,
    ): List<Problem> {
        val other = if (ask == ACTION) "thread(nell)" else "line(keys, 1)"
        val binding = "$things\n$ask\n${option("At eight", right)}${option("At nine", other)}"
        val title =
            SmallTitle(temp.newFolder().toPath(), listOf(story), listOf(binding), files = FILES, patterns = apps)
        val options = CompileOptions(release = release)
        val problems = Emitter.emit(title.source, temp.newFolder().toPath(), options).problemsOrEmpty()
        assertEquals(emptyList(), problems.filter { "malformed" in it.message || "Unknown" in it.message }, right)
        return problems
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

        /** The same evening, and his answer comes before the picture. */
        fun String.photoLast(): String {
            val (photo, rest) = lines().partition { "[photo]" in it }
            val end = rest.indexOfFirst { it.trim() == "! Done" }
            val words = "            10:00 Nell: I have two pictures."
            val first = rest.indexOfFirst { it.trim().startsWith("? ") }
            return (
                rest.take(first) + words + rest.subList(first, end) + photo.map { it.replace("10:00", "10:05") } +
                    rest.drop(end)
            ).joinToString("\n")
        }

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
