package studio.script.compiler.report

import studio.script.model.ir.EpisodePack

/** What an episode brings to the phone that no earlier one has brought: [files], and the [films] among them. */
internal class MediaLoad(
    val films: Set<String>,
    val files: Set<String>,
) {
    /** Pictures, sounds and rooms. Films have a budget of their own. */
    val others: Set<String> = files - films

    /** A room stays open in every later episode. There it is of interest again only when somebody asks about it. */
    fun concerns(row: MediaRow): Boolean = row.item in files || row.kind == MediaKind.WALL || row.questions.isNotEmpty()
}

/** In the order in which they are played. */
internal fun List<EpisodePack>.loads(): Map<EpisodePack, MediaLoad> {
    val there = mutableSetOf<String>()
    return associateWith { pack ->
        val films = pack.filmIds()
        val files = pack.shown() + films + pack.mediaRows().flatMap { it.files }
        MediaLoad(films - there, files - there).also { there += files }
    }
}
