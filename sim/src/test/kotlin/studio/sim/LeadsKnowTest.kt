package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.query.Ledgers
import studio.engine.session.SessionState
import studio.engine.world.Carry
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One key goes round three phones, `titles/_fixtures/three`. Each lead knows what came to him, and no more. */
internal class LeadsKnowTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** What a frame says of the four, who holds the phone in it, and which words he can call his own. */
    private data class Moment(
        val holder: String?,
        val knows: Map<String, Set<String>>,
        val mine: List<String>,
    )

    private fun moment(frame: SessionState) =
        Moment(
            Phones.inHand(frame)?.holder?.value,
            LEADS.associateWith { lead ->
                Ledgers.known(frame, ContactId(lead)).mapTo(mutableSetOf()) { it.fact.value }
            },
            Ledgers.versions(frame, FactId(FENCE)).map { it.words },
        )

    @Test
    fun aChangeOfPhoneTellsNobodyAnything() {
        val title = three()
        val road = EveryRoad()
        val boxes = mutableSetOf<Set<String>>()
        do {
            val moments = mutableListOf<Moment>()
            val end =
                title.evening(title.episodes.first(), Carry(), SEED, Pace.NORMAL, road) { _, frame ->
                    // At this pace every row has its own frame, so the one before a change is really the one before.
                    moments += moment(frame)
                }
            for ((before, after) in moments.zipWithNext().filter { (one, next) -> one.holder != next.holder }) {
                assertEquals(before.knows, after.knows, "${before.holder} gives way to ${after.holder}")
                assertEquals(emptyList(), after.mine, "Those are the words of ${before.holder}")
            }
            val steps = moments.map { it.who(FENCE) }.distinct()
            val fence = listOf(emptySet(), setOf("nell", "joe"), setOf("kit", "nell", "joe"))
            assertEquals(fence, steps, "Ash never hears of it")
            val spoken = moments.filter { it.mine.isNotEmpty() }
            assertEquals(setOf("joe" to listOf(JOE)), spoken.map { it.holder to it.mine }.toSet())
            val box = moments.last().who(BOX)
            assertEquals(if (FlagId("LOCKED") in end.flags) setOf("ash", "kit") else emptySet(), box)
            boxes += box
        } while (road.turn())
        assertEquals(setOf(setOf("ash", "kit"), emptySet()), boxes)
    }

    private fun Moment.who(fact: String): Set<String> = knows.filterValues { fact in it }.keys

    /** The title of the three phones with two things that can be known, compiled as a writer does it. */
    private fun three(): CompiledInputs {
        val root = folder.newFolder("three").toPath()
        Fixtures
            .repoRoot()
            .resolve("titles/_fixtures/three")
            .toFile()
            .copyRecursively(root.toFile(), overwrite = true)
        Files.writeString(root.resolve("book/ledger.toml"), LEDGER)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val emitted = Emitter.emit(source, folder.newFolder("out").toPath())
        val built = assertNotNull(emitted.getOrNull(), "${emitted.problemsOrEmpty()}")
        return checkNotNull(CompiledInputs.read(built).getOrNull())
    }

    private companion object {
        const val SEED = 3L
        const val BOX = "box"
        const val FENCE = "fence"
        const val JOE = "This is Joe. The key is on the fence."
        val LEADS = listOf("ash", "kit", "nell", "joe")
        const val LEDGER =
            "[[fact]]\nid = 'box'\nis = 'Somebody looked in the box'\n" +
                "told = ['e1 message(kit-ash, \"Look in the\")']\n" +
                "[[fact]]\nid = 'fence'\nis = 'Where the key hangs'\n" +
                "told = ['e1 message(nell-joe, \"The key hangs\")', 'e1 message(nell-kit, \"This is Joe\")']\n"
    }
}
