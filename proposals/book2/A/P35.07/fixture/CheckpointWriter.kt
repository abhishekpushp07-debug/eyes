package studio.engine

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import studio.engine.session.SeasonFlow
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Finish
import studio.engine.session.SeasonFlow.Pack
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.TitleId

/** Deliberately limited to one completed result and the fixture's one group and one contact. */
internal object CheckpointWriter {
    @JvmStatic fun main(args: Array<String>) {
        val file = Path.of(args.single())
        val initial = fresh()
        val flow = SeasonFlow(initial, 2, { Pack.Ready }, ::open) { old, saved ->
            check(old === initial && saved.between)
            val row = saved.results.single()
            val temp = Files.createTempFile(file.parent, "stage", ".tmp")
            DataOutputStream(Files.newOutputStream(temp)).use {
                it.writeLong(saved.selection)
                it.writeLong(saved.revision)
                it.writeUTF(row.key.title.value)
                it.writeUTF(row.key.season.value)
                it.writeInt(row.key.episode)
                it.writeUTF(row.result.carry.flag.value)
                it.writeInt(row.result.carry.meter)
                it.writeLong(row.result.playSeconds)
                it.writeLong(row.result.journalHash)
                check(row.facts.threads == setOf(group))
                it.writeBoolean(person in row.facts.members.getValue(group))
                it.writeUTF(row.facts.presence.getValue(person))
                it.writeUTF(row.facts.names.getValue(person))
            }
            Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
        }
        check(flow.finish(Finish(initial, finished)) == next)
        Runtime.getRuntime().halt(73)
    }

    fun read(file: Path): Checkpoint = DataInputStream(Files.newInputStream(file)).use {
        val selection = it.readLong()
        val revision = it.readLong()
        val key = EpisodeKey(TitleId(it.readUTF()), SeasonId(it.readUTF()), it.readInt())
        val carry = Carry(FlagId(it.readUTF()), it.readInt())
        val result = EpisodeResult(carry, it.readLong(), it.readLong())
        val restored = facts(it.readBoolean(), it.readUTF(), it.readUTF())
        require(it.read() == -1)
        Checkpoint(selection, revision, null, listOf(Stored(key, result, restored)))
    }
}
