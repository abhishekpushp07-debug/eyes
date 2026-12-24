package studio.script.cli

import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Carry
import studio.engine.world.World
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** Standalone reports use carried facts. With a pack, report facts after the last accepted input. */
internal class SaveDump(
    private val output: PrintStream,
) {
    fun write(paths: List<Path>): Int {
        val bytes = read(paths.first())
        val file = bytes?.let { SaveCodec.decode(it).getOrNull() }
        if (file == null) {
            output.appendLine("integrity: FAILED")
            return CONTENT_ERROR
        }
        val current = file.current
        val against = paths.getOrNull(AGAINST)
        val result = if (against != null && current != null) replay(against, current) else null
        report(file, result?.step?.world)
        if (against == null || current == null) return SUCCESS
        return when (result) {
            is ReplayResult.Finished -> {
                output.appendLine("replay: OK")
                SUCCESS
            }

            is ReplayResult.Rejected -> {
                output.appendLine("replay: REJECTED input=${result.index}")
                CONTENT_ERROR
            }

            null -> {
                output.appendLine("replay: PACK_UNAVAILABLE")
                CONTENT_ERROR
            }
        }
    }

    private fun report(
        file: SaveFile,
        world: World?,
    ) {
        val current = file.current
        val finished = file.season.results
        val carry = current?.carry ?: finished.lastOrNull()?.carry ?: Carry()
        val flags = world?.flags ?: carry.flags
        val meters = world?.meters ?: carry.meters
        val inventory = world?.inventory ?: carry.inventory
        val times = finished.mapIndexed { index, result -> "${index.inc()}=${result.playSeconds}s" }
        output.appendLine("integrity: OK")
        output.appendLine("title: ${file.titleId.value}")
        output.appendLine("version: ${file.titleVersion}")
        output.appendLine("episode: ${current?.key?.episode ?: NONE}")
        output.appendLine("op: ${current?.opIndex ?: NONE}")
        output.appendLine("journal: ${current?.journal?.inputs?.size ?: NONE}")
        output.appendLine("flags: ${flags.map { it.value }.sorted().joinToString()}")
        output.appendLine("meters: ${meters.map { (id, value) -> "${id.value}=$value" }.sorted().joinToString()}")
        output.appendLine("pins: ${inventory.pins.keys.map { it.value }.sorted().joinToString()}")
        output.appendLine("finished: ${times.joinToString()}")
        output.appendLine("contentHash: ${digest(current?.contentHash)}")
        output.appendLine("structureHash: ${digest(current?.structureHash)}")
    }

    private fun digest(value: String?): String = value?.takeIf(hash::matches) ?: EMPTY

    private fun replay(
        directory: Path,
        current: CurrentEpisode,
    ): ReplayResult? {
        val root = directory.toRealPath()
        val title = TitlePack.decode(read(root.resolve("title.pack"), root) ?: return null).getOrNull() ?: return null
        val key = current.key
        if (title.manifest.id != key.title) return null
        val number = key.episode.toString().padStart(EPISODE_DIGITS, '0')
        val bytes = read(root.resolve("${key.season.value}/e$number.pack"), root) ?: return null
        val expected = PackExpectation(key.title, key.season, key.episode, title.cast)
        val pack = PackReader.read(bytes, expected).getOrNull() ?: return null
        val start = World.start(title, pack, current.carry, current.seed)
        return Replayer.replay(pack, start, current.journal)
    }

    private fun read(
        path: Path,
        root: Path? = null,
    ): ByteArray? {
        if (!Files.isRegularFile(path)) return null
        val real = path.toRealPath()
        if (root != null && !real.startsWith(root)) return null
        if (real.any { it.toString().equals("builders", ignoreCase = true) }) return null
        return Files.readAllBytes(real)
    }

    private companion object {
        const val AGAINST = 1
        const val NONE = 0
        const val EPISODE_DIGITS = 2
        const val EMPTY = "-"
        val hash = Regex("[a-fA-F0-9]{64}")
    }
}
