package studio.engine

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.collections.immutable.persistentListOf
import studio.engine.ColdRoads.member
import studio.engine.ColdRoads.one
import studio.engine.ColdRoads.room
import studio.engine.ColdRoads.roster
import studio.engine.ColdRoads.rows
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.*
import studio.kernel.SeasonId
import studio.kernel.TitleId

/** Test adapter for exactly two completed mini episodes. Only the variable fields go on disk. */
internal object ColdFile {
    @JvmStatic fun main(args: Array<String>) {
        val dir = Path.of(args.single())
        for (index in 0..1) ColdRoads.finish(index) { saved ->
            val temp = Files.createTempFile(dir, "save", ".tmp")
            DataOutputStream(Files.newOutputStream(temp)).use { out ->
                check(saved.between && saved.results.size == 2)
                out.writeLong(saved.selection)
                out.writeLong(saved.revision)
                for ((key, result, facts) in saved.results) {
                    val code = result.replay.codes.single()
                    val compact = EpisodeResult(
                        Carry(), Stats(), journalHash = result.journalHash, replay = result.replay,
                    )
                    check(result == compact)
                    check(facts.names.isEmpty() && facts.presence.isEmpty() && facts.threads == setOf(room))
                    val present = member in facts.members.getValue(room)
                    check(facts.members == mapOf(room to if (present) listOf(member) else emptyList()))
                    out.writeUTF(key.title.value)
                    out.writeUTF(key.season.value)
                    out.writeInt(key.episode)
                    out.writeLong(result.journalHash)
                    out.writeLong(result.replay.seed)
                    out.writeInt(code)
                    out.writeBoolean(present)
                }
            }
            Files.move(temp, dir.resolve("road$index"), ATOMIC_MOVE)
        }
    }

    fun read(path: Path): Checkpoint = DataInputStream(Files.newInputStream(path)).use { input ->
        val selection = input.readLong()
        val revision = input.readLong()
        var facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
        val results = List(2) { i ->
            val key = EpisodeKey(TitleId(input.readUTF()), SeasonId(input.readUTF()), input.readInt())
            require(key == one.copy(episode = i + 1))
            val hash = input.readLong()
            val seed = input.readLong()
            val code = input.readInt()
            if (i == 0) {
                require(code in 0..1 && hash == 101L + code && seed == 41L)
                facts = checkNotNull(facts.afterEpisode(roster, rows, setOf(code + 1)).getOrNull())
            } else {
                require(code == 0 && hash == 200L && seed == 42L)
            }
            val present = input.readUnsignedByte()
            require(present in 0..1)
            val members = if (present == 1) listOf(member) else emptyList()
            val persisted = SeasonRoster(roster.contacts, mapOf(room to members), setOf(room))
            val decoded = checkNotNull(SeasonFacts.start(persisted).getOrNull())
            require(decoded == facts)
            val result = EpisodeResult(
                Carry(), Stats(), journalHash = hash, replay = Replay(seed, persistentListOf(code)),
            )
            Stored(key, result, decoded)
        }
        require(input.read() == -1)
        Checkpoint(selection, revision, null, results)
    }
}
