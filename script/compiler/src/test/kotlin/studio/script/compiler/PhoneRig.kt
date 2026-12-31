package studio.script.compiler

import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A title of one chapter with four people in it, written into a folder of its own and compiled as any other. */
internal class PhoneRig : TemporaryFolder() {
    /** [bind] is the file beside the script, [cast] stands in place of the usual four people. */
    fun source(
        script: String,
        phones: String? = null,
        bind: String? = null,
        cast: String? = null,
        papers: String? = null,
    ): TitleSource {
        val root = newFolder().toPath()
        val files =
            mapOf(
                "title.toml" to TITLE,
                "cast.toml" to (cast?.trimIndent() ?: CAST),
                "seasons/s1/e1.story" to "= EP 1 | One | 1 Jan 2030 | Three phones.\n" + script.trimIndent() + "\n",
                "seasons/s1/e1.bind.toml" to bind?.trimIndent(),
                "book/phones.toml" to phones?.trimIndent(),
                "files.toml" to papers?.trimIndent(),
            )
        for ((name, text) in files) {
            val file = root.resolve(name)
            Files.createDirectories(file.parent)
            if (text != null) Files.writeString(file, text)
        }
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    fun errors(
        script: String,
        phones: String? = null,
        bind: String? = null,
        cast: String? = null,
        papers: String? = null,
    ): List<Problem> = Emitter.prepare(source(script, phones, bind, cast, papers), CompileOptions()).errors()

    /** The same title with a second chapter, which brings its own first line. */
    fun chapters(
        first: String,
        second: String,
        bind: String? = null,
    ): TitleSource {
        val root = source(first).titleDir
        val title = root.resolve("title.toml")
        val one = "file = 'e1.story' }"
        val written = Files.readString(title).replace(one, "$one, { id = 'e2', number = 2, file = 'e2.story' }")
        Files.writeString(title, written)
        Files.writeString(root.resolve("seasons/s1/e2.story"), second + "\n")
        if (bind != null) Files.writeString(root.resolve("seasons/s1/e2.bind.toml"), bind.trimIndent())
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    /** Warnings too. */
    fun problems(
        script: String,
        phones: String? = null,
        cast: String? = null,
    ): List<Problem> = Emitter.prepare(source(script, phones, cast = cast), CompileOptions()).compilation.problems

    fun played(
        script: String,
        phones: String? = null,
        bind: String? = null,
        cast: String? = null,
    ): Pair<TitlePack, EpisodePack> {
        val result = Emitter.prepare(source(script, phones, bind, cast), CompileOptions())
        assertEquals(emptyList(), result.errors())
        val title = assertNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
        return title to assertNotNull(PackCodec.V1.decode(result.files.getValue("s1/e01.pack")).getOrNull())
    }

    private fun PreparedTitle.errors() = compilation.problems.filter { it.severity == Severity.ERROR }

    companion object {
        private val TITLE =
            """
            id = 'phones'
            name = 'Three phones'
            version = 1
            engineApi = 1
            seasons = [{ id = 's1', name = 'One', episodes = [{ id = 'e1', number = 1, file = 'e1.story' }] }]
            apps = [
                { id = 'chat', kind = 'chat', label = 'Chats' },
                { id = 'messages', kind = 'messages', label = 'Messages' },
                { id = 'files', kind = 'files', label = 'Files' },
                { id = 'book', kind = 'ledger', label = 'Day book' },
                { id = 'evidence', kind = 'evidence', label = 'Evidence' },
            ]
            """.trimIndent()
        private val CAST =
            """
            contacts = [
                { id = 'self', name = 'ME', kind = 'ME' },
                { id = 'ash', name = 'Ash' },
                { id = 'kit', name = 'Kit' },
                { id = 'nana', name = 'Nana' },
            ]
            threads = [
                { id = 'kit', written = 'Kit', title = 'Kit', kind = 'CHAT', host = 'chat', members = ['self', 'kit'] },
                { id = 'crew', written = 'GROUP · Crew', title = 'Crew', kind = 'GROUP', host = 'chat', members = ['self', 'ash', 'kit', 'nana'] },
            ]
            """.trimIndent()

        /** Two answers, of which the first one leaves the flag SEEN. */
        const val REPLY = "? Reply\n- [ok] Yes => Kit: \"Good.\" {SEEN}\n- [ok] No => Kit: \"Pity.\"\n"

        /** Ash's phone from nine o'clock on, with one message from Kit. */
        const val MORNING = "# PHONE: Ash, from 09:00\n@ Kit\n09:01 Kit: Look.\n"

        /** Ash's morning, the same morning on Kit's phone, and Ash again five minutes in. */
        val HOUR =
            """
            # PHONE: Ash, from 09:00
            @ Kit
            09:01 Kit: Where?
            09:04 ME: At the gate.
            # PHONE: Kit, from 09:20
            # AWAY: 09:00 to 09:20
            @ Ash
            09:04 Ash: At the gate.
            09:06 Kit: Coming.
            # AWAY END
            @ GROUP · Crew
            09:21 ME: I am here.
            09:22 Nana: Good.
            # PHONE: Ash, from 09:05, the same morning again
            @ Kit
            09:06 Kit: Coming.
            @ GROUP · Crew
            09:15 Nana: Rain.
            ! 09:30 · Kit: Later
            """.trimIndent()
    }
}
