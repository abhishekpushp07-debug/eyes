package studio.script.cli.round

import studio.script.cli.EpisodeFile
import studio.script.cli.TitleFolder
import studio.script.cli.nameThe
import studio.script.cli.refuse
import studio.script.model.pack.PackCodec
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack

/**
 * The episodes as the two builds before this one had them, wherever they were built differently since. Whoever is in the
 * middle of one finishes it there, and whoever has finished it can look back at it. Two builds back at most.
 *
 * [previous] is the build before this one as it was handed out, with the editions that it carried itself.
 */
internal class OpenEvenings(
    private val previous: TitleFolder,
    now: List<EpisodeFile>,
) {
    /** By their place in the build, which the phone knows from the fingerprint in the save. */
    val editions: Map<String, EpisodeFile>

    init {
        val here = now.map { it.edition() }.toSet()
        val last = EpisodeFile.all(previous).associateBy { it.edition() } - here
        val before = previous.files.keys.filter { it.startsWith(LAST) }.associate(::carried) - here - last.keys
        editions = last.mapKeys { (edition, _) -> LAST + edition } + before.mapKeys { (edition, _) -> BEFORE + edition }
    }

    val files: Map<String, ByteArray> get() = editions.mapValues { (_, episode) -> PackCodec.V1.encode(episode.pack) }

    /** The new title has to know every name an old edition says. So a picture leaves a title one round after its episode. */
    fun mustBeKnownTo(title: TitlePack) {
        for ((what, gone) in missing(previous.pack, title)) {
            for (episode in editions.values) {
                val name = gone.firstOrNull(episode.words::nameThe) ?: continue
                refuse(
                    "${episode.slot} as an earlier build had it names the $what $name. " +
                        "Leave it in the title for one more round",
                )
            }
        }
    }

    /** One sentence for whoever builds, or nothing when there is nothing to carry. */
    fun weight(): String? {
        val bytes = files.values.sumOf { it.size }.takeIf { it > 0 } ?: return null
        val slots = editions.values.map { it.slot }.distinct()
        return "Earlier editions: ${editions.size} of ${slots.joinToString()}, ${(bytes + KILO - 1) / KILO} kB"
    }

    private fun carried(path: String): Pair<String, EpisodeFile> {
        val edition = path.removePrefix(LAST)
        val pack = PackCodec.V1.decode(previous.files.getValue(path)).getOrNull() ?: refuse("$path does not open")
        return edition to EpisodeFile(edition.substringBeforeLast('/'), pack, emptySet())
    }

    private fun EpisodeFile.edition() = "$slot/${StructureHash.of(pack)}.pack"

    private companion object {
        const val LAST = "earlier/1/"
        const val BEFORE = "earlier/2/"
        const val KILO = 1024
    }
}
