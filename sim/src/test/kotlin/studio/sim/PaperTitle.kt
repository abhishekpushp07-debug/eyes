package studio.sim

import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertNotNull

/** Two evenings with a spare key and the paper on which everybody signs for it, written for these tests and compiled. */
internal object PaperTitle {
    const val RECEIPT = "Rask signed for it"

    /** The title as the phone reads it, and every fault with the place where it stands. */
    fun compile(files: Map<String, String>): Pair<CompiledInputs?, List<Pair<String, String>>> {
        val root = Files.createTempDirectory("paper")
        try {
            val folder = root.resolve("paper")
            for ((name, text) in files) write(folder.resolve(name), text)
            val source = assertNotNull(ManifestReader.read(folder).getOrNull())
            val problems = Emitter.emit(source, root.resolve("packs")).problemsOrEmpty()
            val faults = problems.filter { it.severity == Severity.ERROR }
            val title = if (faults.isEmpty()) CompiledInputs.read(root.resolve("packs/paper")).getOrNull() else null
            return title to faults.map { "${it.ref?.file?.substringAfterLast('/')} ${it.ref?.line}" to it.message }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    fun write(
        file: Path,
        text: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, text.trimIndent() + "\n")
    }

    /** The same evenings with a letter, and the question of the second is about one of its lines. */
    val LETTER: Map<String, String>
        get() {
            val files = FILES.getValue("files.toml").trimIndent().replace("label", "letter")
            val file = files.replace("log = ", "doc = ").replace("\"log\"", "\"document\"")
            val pages = "[[doc]]\nid = \"letter\"\ntemplate = \"typewritten\"\npages = [\"Dear Ona\\nRask has it\"]"
            val asks =
                FILES
                    .getValue("seasons/s1/e2.bind.toml")
                    .replace("log(label)", "doc(letter)")
                    .replace("time(07:00,08:00)", "line(letter, 1)")
                    .replace("time(08:00,11:00)", "line(letter, 2)")
            return FILES - "book/ledger.toml" +
                mapOf("files.toml" to file, "seasons/s1/e1.bind.toml" to pages, "seasons/s1/e2.bind.toml" to asks)
        }

    /** The question of the second evening comes on the third, with a paper that nobody had before. */
    fun Map<String, String>.threeEvenings(): Map<String, String> {
        val second = "{ id = \"e2\", number = 2, file = \"e2.story\" },"
        val receipt =
            """

            [[file]]
            id = "receipt"
            folder = "box"
            name = "Receipt"
            kind = "document"
            doc = "receipt"
            date = "3 Mar 2031"
            visibleFrom = { episode = 3, anchor = 'message(tove, "You still have")' }
            """
        val page = "\n\n[[doc]]\nid = \"receipt\"\ntemplate = \"typewritten\"\npages = [\"$RECEIPT\"]"
        val asks = getValue("seasons/s1/e2.story").replace("EP 2", "EP 3").replace("2 Mar", "3 Mar")
        return this - "seasons/s1/e2.bind.toml" +
            mapOf(
                "title.toml" to
                    getValue("title.toml").replace(second, second + second.replace("2", "3")),
                "files.toml" to getValue("files.toml").trimIndent() + receipt.trimIndent(),
                "seasons/s1/e3.bind.toml" to getValue("seasons/s1/e2.bind.toml").trimIndent() + page,
                "seasons/s1/e3.story" to asks,
                "seasons/s1/e2.story" to
                    """
                    = EP 2 | A quiet day | 2 Mar 2031 | Nobody asks for the key today, and nobody brings it back.
                    @ Tove
                    09:00 Tove: Nothing today.
                    ! Done
                    """,
            )
    }

    /** The evening in between brings a paper too, and nobody asks about that one. */
    fun Map<String, String>.withANote(): Map<String, String> {
        val note =
            """


            [[file]]
            id = "note"
            folder = "box"
            name = "Note"
            kind = "document"
            doc = "note"
            date = "2 Mar 2031"
            visibleFrom = { episode = 2, anchor = 'message(tove, "Nothing today")' }
            """
        val page = "[[doc]]\nid = \"note\"\ntemplate = \"typewritten\"\npages = [\"Nothing at all\"]"
        return this +
            mapOf(
                "files.toml" to getValue("files.toml").trimIndent() + note.trimIndent(),
                "seasons/s1/e2.bind.toml" to page,
            )
    }

    val FILES =
        mapOf(
            "title.toml" to
                """
                id = "paper"
                name = "Paper"
                version = 1
                engineApi = 1
                vocab = { me = "ME", tools = { CLOCK = "clock" } }
                seasons = [{ id = "s1", name = "One", episodes = [
                  { id = "e1", number = 1, file = "e1.story" },
                  { id = "e2", number = 2, file = "e2.story" },
                ] }]
                apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" }]
                """,
            "cast.toml" to
                """
                contacts = [
                  { id = "ona", name = "Ona", kind = "ME" },
                  { id = "tove", name = "Tove", kind = "PERSON" },
                  { id = "rask", name = "Rask", kind = "PERSON" },
                ]
                threads = [
                  { id = "tove", written = "Tove", title = "Tove", kind = "CHAT", host = "chat", members = ["ona", "tove"] },
                  { id = "rask", written = "Rask", title = "Rask", kind = "CHAT", host = "chat", members = ["ona", "rask"] },
                ]
                """,
            "files.toml" to
                """
                folder = [{ id = "box", name = "Box" }]
                [[file]]
                id = "label"
                folder = "box"
                name = "Label"
                kind = "log"
                log = "label"
                date = "1 Mar 2031"
                visibleFrom = "always"
                """,
            // Two rows for one page, as for a page that is true in one world and lies in the other.
            "book/ledger.toml" to
                """
                paper = [
                  { file = "label", thing = "spare key", who = 1, until = 2 },
                  { file = "label", thing = "spare key", who = 1, until = 2 },
                ]
                """,
            "seasons/s1/e1.bind.toml" to
                """
                [[log]]
                id = "label"
                columns = ["Taken by", "Until"]
                rows = [
                  { time = "07:00", text = "Hook", cells = ["Tove", "08:00"] },
                  { time = "08:00", text = "Hook", cells = ["Rask", "09:30"] },
                  { time = "11:00", text = "Hook", cells = ["Tove", "still here"] },
                ]
                """,
            "seasons/s1/e1.story" to
                """
                = EP 1 | The hook | 1 Mar 2031 | A spare key hangs on a hook, and everybody signs for it.
                @ Tove
                12:00 Tove: Whoever takes the key signs the label.
                * Tove sent a document · Label
                12:01 Tove: Keep it for me.
                ! Done
                """,
            "seasons/s1/e2.bind.toml" to
                """
                [[choice]]
                at = "CLOCK"
                present = "tool"
                tool = "clock"
                artifact = "log(label)"
                missLimit = 3
                [[choice.option]]
                at = "Before eight"
                targets = ["time(07:00,08:00)"]
                [[choice.option]]
                at = "Before eleven"
                targets = ["time(08:00,11:00)"]
                """,
            "seasons/s1/e2.story" to
                """
                = EP 2 | The hour | 2 Mar 2031 | Somebody else had the key, and the label knows when.
                @ Tove
                09:00 Tove: You still have the label.
                ? CLOCK · When did nobody have the key?
                - [x] Before eight => Tove: "Then it was with me."
                - [ok] Before eleven => Tove: "So long?"
                ! Done
                """,
        )
}
