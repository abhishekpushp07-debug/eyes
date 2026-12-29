package studio.script.compiler

import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A title of one chapter with four people in it, written into a folder of its own and compiled as any other. */
internal class PhoneRig : TemporaryFolder() {
    fun prepared(
        script: String,
        phones: String? = null,
    ): PreparedTitle {
        val root = newFolder().toPath()
        Files.writeString(root.resolve("title.toml"), TITLE)
        Files.writeString(root.resolve("cast.toml"), CAST)
        val season = Files.createDirectories(root.resolve("seasons/s1"))
        Files.writeString(
            season.resolve("e1.story"),
            "= EP 1 | One | 1 Jan 2030 | Three phones.\n" + script.trimIndent() + "\n",
        )
        if (phones !=
            null
        ) {
            Files.writeString(
                Files.createDirectories(root.resolve("book")).resolve("phones.toml"),
                phones.trimIndent(),
            )
        }
        return Emitter.prepare(assertNotNull(ManifestReader.read(root).getOrNull()), CompileOptions())
    }

    fun errors(
        script: String,
        phones: String? = null,
    ): List<Problem> = prepared(script, phones).compilation.problems.filter { it.severity == Severity.ERROR }

    fun played(
        script: String,
        phones: String? = null,
    ): Pair<TitlePack, EpisodePack> {
        val result = prepared(script, phones)
        val faults = result.compilation.problems.filter { it.severity == Severity.ERROR }
        assertTrue(faults.isEmpty(), faults.toString())
        val title = assertNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
        return title to assertNotNull(PackCodec.V1.decode(result.files.getValue("s1/e01.pack")).getOrNull())
    }

    companion object {
        private val TITLE =
            """
            id = 'phones'
            name = 'Three phones'
            version = 1
            engineApi = 1
            seasons = [{ id = 's1', name = 'One', episodes = [{ id = 'e1', number = 1, file = 'e1.story' }] }]
            apps = [{ id = 'chat', kind = 'chat', label = 'Chats' }]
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

        /** Ash's morning, the same morning on Kit's phone, and Ash again five minutes in. */
        val HOUR =
            """
            # PHONE: Ash, from 09:00
            @ Kit
            09:01 Kit: Where?
            09:04 ME: At the gate.
            @ GROUP · Crew
            09:15 Nana: Rain.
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
            ! 09:30 · Kit: Later
            """.trimIndent()
    }
}
