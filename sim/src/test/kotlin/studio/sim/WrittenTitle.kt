package studio.sim

import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A title of one episode, compiled from the writer's lines into packs and read back as the phone reads them. */
internal class WrittenTitle : TemporaryFolder() {
    fun compile(
        script: String,
        cast: String,
        binding: String = "",
        manifest: String = "",
    ): CompiledInputs {
        val root = this.root.toPath().resolve(ID)
        val out = newFolder().toPath()
        val texts =
            listOf(
                "title.toml" to MANIFEST.trimIndent() + "\n" + manifest.trimIndent(),
                "cast.toml" to cast,
                "seasons/s1/e1.story" to script,
                "seasons/s1/e1.bind.toml" to binding,
            )
        for ((name, text) in texts) {
            val file = root.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text.trimIndent() + "\n")
        }
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val faults = Emitter.emit(source, out).problemsOrEmpty().filter { it.severity == Severity.ERROR }
        assertEquals(emptyList(), faults.map { "${it.ref?.line} ${it.message}" })
        return assertNotNull(CompiledInputs.read(out.resolve(ID)).getOrNull())
    }

    /** The same title once more, with the line of every instruction. */
    fun lowered(): List<LoweredEpisode> = checkNotNull(DevelopmentInputs.read(root.toPath().resolve(ID)).getOrNull())

    private companion object {
        const val ID = "written"
        const val MANIFEST = """
            id = 'written'
            name = 'Written'
            version = 1
            engineApi = 1
            vocab = { replyPrompts = ['Reply'] }
            seasons = [{ id = 's1', name = 'One', episodes = [{ id = 'e1', number = 1, file = 'e1.story' }] }]
            apps = [{ id = 'chat', kind = 'chat', label = 'Chats' }, { id = 'phone', kind = 'calls', label = 'Phone' },
                { id = 'evidence', kind = 'evidence', label = 'Evidence' }]
        """
    }
}
