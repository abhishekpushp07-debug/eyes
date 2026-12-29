package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.readBytes
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The title that holds every form of answer as docs/bindings/targets.md shows it, played once for each of them. */
internal class EveryAnswerTest {
    @get:Rule val temporary = TemporaryFolder()

    // The packs as they ship. The info pages are only in these.
    private val folder: Path by lazy {
        val source = ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/heads")).getOrNull()
        val made = Emitter.emit(assertNotNull(source), temporary.newFolder().toPath())
        assertNotNull(made.getOrNull(), "${made.problemsOrEmpty()}")
    }

    @Test
    fun whatAnOptionNamesIsTakenWhenThePlayerGivesIt() {
        val title = assertNotNull(TitlePack.decode(folder.resolve("title.pack").readBytes()).getOrNull())
        val pack = assertNotNull(PackCodec.V1.decode(folder.resolve("s1/e01.pack").readBytes()).getOrNull())
        val waiting = Vm.run(pack, World.start(title, pack))
        val options = pack.interactions.single().options
        assertTrue(options.size > MANY)
        val taken =
            options.map { option ->
                val given = Input.Submit(FIRST, asThePlayer(option.targets.single()))
                val after = Vm.apply(pack, waiting.world, given).getOrNull()
                after
                    ?.world
                    ?.flags
                    .orEmpty()
                    .toList()
            }
        assertEquals(options.map { it.flags }, taken)
    }

    /** The star is the writer's word for "and anything after". A player gives the thing itself. */
    private fun asThePlayer(target: Target): Target =
        if (target is Target.Sequence && target.openTail) {
            Target.Sequence(target.items + Target.Pin(PinId("P02")))
        } else {
            target
        }

    private companion object {
        const val FIRST = 0
        const val MANY = 25
    }
}
