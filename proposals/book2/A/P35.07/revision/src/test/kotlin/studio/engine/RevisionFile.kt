package studio.engine

import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.WRITE
import kotlinx.collections.immutable.persistentListOf
import studio.engine.save.AtomicFile
import studio.engine.session.FileSpace
import studio.engine.session.SeasonFlow.Active
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Journal
import studio.engine.world.Replay

/** Test-only encoding of two cold histories, a replay-only fork, and an empty third journal or result. */
internal class RevisionFile(private val dir: Path) : FileSpace {
    val three = ColdRoads.one.copy(episode = 3)
    private val slot = AtomicFile(this, "main", "backup", "temp")
    private val end = ColdRoads.finish(0).results.last().result
    val third = end.copy(journalHash = 300, replay = Replay(43, persistentListOf(0)))

    fun history(road: Int): List<Stored> {
        require(road in 0..2)
        val rows = ColdRoads.finish(road % 2).results
        if (road != 2) return rows
        val replay = end.replay.copy(codes = persistentListOf(1))
        return listOf(rows.first(), rows.last().copy(result = end.copy(replay = replay)))
    }

    fun install(save: Checkpoint) {
        val road = (0..2).single { history(it) == save.results.take(2) }
        val phase = when {
            !save.between -> 1
            save.results.size == 3 -> 2
            else -> 0
        }
        val bytes = ByteBuffer.allocate(18).putLong(save.selection).putLong(save.revision)
            .put(road.toByte()).put(phase.toByte()).array()
        val decoded = decode(bytes)
        check(decoded.results == save.results && decoded.current == save.current)
        slot.replace(bytes, rotate = read("main") != null)
    }

    fun load(): Checkpoint = decode(checkNotNull(read("main")))

    private fun decode(bytes: ByteArray): Checkpoint {
        require(bytes.size == 18)
        val input = ByteBuffer.wrap(bytes)
        val selection = input.long
        val revision = input.long
        val rows = history(input.get().toInt())
        val phase = input.get().toInt()
        require(phase in 0..2)
        val active = if (phase == 1) Active(three, Journal()) else null
        val saved = if (phase == 2) rows + Stored(three, third, rows.last().facts) else rows
        return Checkpoint(selection, revision, active, saved)
    }

    override fun read(name: String): ByteArray? =
        dir.resolve(name).takeIf { Files.exists(it) }?.let(Files::readAllBytes)

    override fun writeTemp(name: String, bytes: ByteArray) {
        Files.write(dir.resolve(name), bytes)
    }

    override fun sync(name: String) {
        FileChannel.open(dir.resolve(name), WRITE).use { it.force(true) }
    }

    override fun rename(from: String, to: String): Boolean {
        Files.move(dir.resolve(from), dir.resolve(to), ATOMIC_MOVE)
        return true
    }

    override fun delete(name: String) {
        Files.deleteIfExists(dir.resolve(name))
    }

    override fun list() = persistentListOf(*checkNotNull(dir.toFile().list()))
}
