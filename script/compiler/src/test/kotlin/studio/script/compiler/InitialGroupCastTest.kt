package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class InitialGroupCastTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun firstMembershipEventSetsTheOpeningRosterSeparatelyForEachGroup() {
        val root = temporary.root.toPath()
        Files.writeString(
            root.resolve("title.toml"),
            """
            id = 'chat-test'
            name = 'Example chats'
            version = 1
            engineApi = 1
            seasons = [{ id = 's1', name = 'One', episodes = [
                { id = 'e1', number = 1, file = 'e1.story' },
                { id = 'e2', number = 2, file = 'e2.story' },
            ] }]
            apps = [{ id = 'chat', kind = 'chat', label = 'Chats' }]
            """.trimIndent(),
        )
        Files.writeString(
            root.resolve("cast.toml"),
            """
            contacts = [
                { id = 'sam', name = 'Sam' },
                { id = 'lee', name = 'Lee' },
                { id = 'nia', name = 'Nia Vale' },
                { id = 'self', name = 'ME', kind = 'ME' },
            ]
            threads = [
                { id = 'atrium', written = 'GROUP · Atrium', kind = 'GROUP', title = 'Atrium', host = 'chat', members = ['sam', 'lee', 'nia', 'self'] },
                { id = 'quiet', written = 'GROUP · Quiet', kind = 'GROUP', title = 'Quiet', host = 'chat', members = ['sam', 'nia'] },
                { id = 'side', written = 'Side', kind = 'CHAT', title = 'Side', host = 'chat', members = ['sam', 'nia'] },
            ]
            """.trimIndent(),
        )
        val season = Files.createDirectories(root.resolve("seasons/s1"))
        Files.writeString(
            season.resolve("e1.story"),
            """
            = EP 1 | First | 1 Jan 2028 | Open the chats
            @ GROUP · Atrium
            * Lee left
            @ GROUP · Quiet
            * Sam created this group · Nia Vale
            * Sam added Nia
            @ Side
            * Sam added Nia
            ! Check again tomorrow
            """.trimIndent(),
        )
        Files.writeString(
            season.resolve("e2.story"),
            """
            = EP 2 | Second | 2 Jan 2028 | Follow the chats
            @ GROUP · Atrium
            * Sam added Lee
            * Sam added +91 •••• 0042 Nia
            * you joined using this group's invite link
            ! End of the test
            """.trimIndent(),
        )

        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val result = Emitter.prepare(source, CompileOptions())
        assertTrue(
            result.compilation.problems.none { it.severity == Severity.ERROR },
            result.compilation.problems.toString(),
        )
        val pack = assertNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
        assertEquals(source.cast.contacts, pack.cast.contacts)
        assertEquals(
            mapOf("atrium" to listOf("sam", "lee"), "quiet" to listOf("sam", "nia"), "side" to listOf("sam", "nia")),
            pack.cast.threads.associate { it.id.value to it.members.map { member -> member.value } },
        )
        val warnings = result.compilation.problems.filter { it.code == ProblemCode.BIND_INVALID }
        assertEquals(listOf("nia", "self"), warnings.map { it.message.substringAfter("lists '").substringBefore("'") })
        assertTrue(warnings.all { it.severity == Severity.WARNING && it.ref?.file == "cast.toml" })
    }
}
