package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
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
        assertEquals(Status.ENDED, driver.world.status)
        val actual = driver.checkedSize(inputs)
        System.out.appendLine("Episode ${inputs.size} inputs ${actual}B.")

        // Stay one step short of the ending so the VM can accept further bookmark changes.
        val prefix = inputs.dropLast(ENDING_INPUTS).take(STRESS)
        inputs.clear()
        driver.start(EPISODE)
        prefix.forEach { driver.apply(it) }
        val (thread, chat) =
            driver.world.threads.entries
                .first { (_, state) -> state.items.any { it is Item.Bubble } }
        val seq = chat.items.first { it is Item.Bubble }.seq
        val pin = PlayerPin(thread, seq, EPISODE)
        repeat(STRESS - prefix.size) {
            val saved = pin in driver.world.inventory.playerPins
            driver.apply(if (saved) Input.DropPin(thread, seq) else Input.SavePin(thread, seq))
        }
        assertEquals(Status.RUNNING, driver.world.status)
        assertEquals(STRESS, inputs.size)
        assertEquals(STRESS, driver.world.stats.inputs)
        val large = driver.checkedSize(inputs)
        System.out.appendLine("Stress $STRESS accepted inputs ${large}B.")
    }

    private fun StoryDriver.checkedSize(inputs: List<Input>): Int {
        val (title, pack) = fixture
        val current =
            CurrentEpisode(
                world.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                journal = Journal(inputs.toPersistentList()),
                director = DirectorSnapshot(revealed = world.seq, ended = world.status == Status.ENDED),
                opIndex = world.cursor.pc,
                totalOps = pack.ops.size,
            )
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        val bytes = SaveCodec.encode(file)
        assertTrue(bytes.size < LIMIT)
        val decoded = assertNotNull(SaveCodec.decode(bytes).getOrNull())
        assertEquals(file, decoded)
        val saved = assertNotNull(decoded.current)
        val start = World.start(title, pack, saved.carry, saved.seed)
        val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, saved.journal))
        assertEquals(WorldHash.of(world), WorldHash.of(replay.step.world))
        return bytes.size
    }

    private fun code(bytes: ByteArray) = assertIs<Outcome.Err>(SaveCodec.decode(bytes)).problems.single().code

    private companion object {
        const val MASK = 1
        const val ENDING_INPUTS = 1
        const val EPISODE = 1
        const val FUTURE = 99
        const val STRESS = 300
        const val LIMIT = 65_536
    }
}
