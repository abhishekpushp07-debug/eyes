package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class SaveCodecTest {
    @Test
    fun changingAnySingleByteOrTruncatingIsDetectedBeforeParsing() {
        val file = miniSave()
        val encoded = SaveCodec.encode(file)
        assertEquals(file, SaveCodec.decode(encoded).getOrNull())
        for (index in encoded.indices) {
            val changed = encoded.copyOf()
            changed[index] = (changed[index].toInt() xor MASK).toByte()
            assertEquals(ProblemCode.SAVE_CORRUPT, code(changed))
            assertEquals(ProblemCode.SAVE_CORRUPT, code(encoded.copyOf(index)))
        }
        assertEquals(ProblemCode.SAVE_NOT_A_SAVE, code("another file".encodeToByteArray()))
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, code(SaveCodec.encode(file.copy(formatVersion = FUTURE))))
        System.out.appendLine("Mutations and truncations per category: ${encoded.size}")
    }

    @Test
    fun firstEpisodeFitsTheBudgetAndSoDoesAThreeHundredInputJournal() {
        val inputs = mutableListOf<Input>()
        val driver = EngineDriver.forTitle(referenceId) { _, input -> if (input != null) inputs.add(input) }
        driver.start(EPISODE)
        driver.runPolicy(FirstRight)
        val (title, pack) = driver.fixture
        val current =
            CurrentEpisode(
                driver.world.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                journal = Journal(inputs.toPersistentList()),
                director = DirectorSnapshot(revealed = driver.world.seq, ended = true),
                opIndex = driver.world.cursor.pc,
                totalOps = pack.ops.size,
            )
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        val actual = size(file)
        val expanded = List(STRESS) { inputs[it % inputs.size] }.toPersistentList()
        val large = size(file.copy(current = current.copy(journal = Journal(expanded))))
        System.out.appendLine("Episode ${inputs.size} inputs ${actual}B. Stress $STRESS inputs ${large}B.")
    }

    private fun size(file: SaveFile): Int {
        val bytes = SaveCodec.encode(file)
        assertTrue(bytes.size < LIMIT)
        assertEquals(file, SaveCodec.decode(bytes).getOrNull())
        return bytes.size
    }

    private fun code(bytes: ByteArray) = assertIs<Outcome.Err>(SaveCodec.decode(bytes)).problems.single().code

    private companion object {
        const val MASK = 1
        const val EPISODE = 1
        const val FUTURE = 99
        const val STRESS = 300
        const val LIMIT = 65_536
    }
}
