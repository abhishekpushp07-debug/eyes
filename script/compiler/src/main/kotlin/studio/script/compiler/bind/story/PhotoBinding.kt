package studio.script.compiler.bind.story

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.story.PhonesTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts

/** The galleries of one episode while each picture still names the line of the script that adds it. */
internal class BoundPhotos(
    val rows: List<Row>,
    private val table: PhotoTable,
) {
    class Row(
        val photo: Photo,
        val facts: PictureFacts?,
        val moment: Item?,
        val block: BindingBlock,
    )

    fun lower(episode: LoweredEpisode): Outcome<PhotoTable> {
        val problems = mutableListOf<Problem>()
        val photos =
            rows.map { row ->
                val after = row.moment?.let { episode.operation(it.ref) }
                if (row.moment != null && after == null) {
                    problems.add(row.fault("at names a line of an old conversation, choose one that arrives"))
                }
                row.photo.copy(after = after)
            }
        return problems.orElse { PhotoTable(table.albums, photos, table.facts, table.keepDays) }
    }
}

private const val ALBUM = "album"
private const val PHOTO = "photo"
private val code = ProblemCode.BIND_ALBUM_INVALID
private val kinds = Photo.Kind.entries.associateBy { it.name.lowercase() }

private fun BoundPhotos.Row.fault(text: String): Problem = fault(PHOTO, text, code, block.ref)

/** `[[album]]` and `[[photo]]`. All faults of the cells are said at once, then all faults of the sense. */
internal class PhotoBinding(
    private val anchors: Anchors,
    private val phones: PhonesTable?,
    private val art: Collection<ArtBinding>,
) {
    private val problems = mutableListOf<Problem>()

    fun read(
        albums: List<BindingBlock>,
        photos: List<BindingBlock>,
    ): Outcome<BoundPhotos> {
        val homes = albums.mapNotNull { album(Cells(ALBUM, code, it, problems)) }
        val rows = photos.mapNotNull { photo(Cells(PHOTO, code, it, problems)) }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val facts = rows.mapNotNull { row -> row.facts?.let { row.photo.asset to it } }.toMap()
        val table = PhotoTable(homes, rows.map { it.photo }, facts)
        val wrong = table.faults().takeIf { it.isNotEmpty() }?.at(mapOf(ALBUM to albums, PHOTO to photos), code)
        problems.addAll(wrong.orEmpty() + rows.mapNotNull { copyFault(it, facts) ?: messageFault(it) })
        return problems.orElse { BoundPhotos(rows, table) }
    }

    private fun album(cells: Cells): PhotoTable.Album? {
        val id = cells.need("id")
        val name = cells.need("name")
        val phone = cells.phone(phones)
        return if (id == null || name == null || phone == null) null else PhotoTable.Album(id, name, phone)
    }

    private fun photo(cells: Cells): BoundPhotos.Row? {
        val facts = PictureFacts(cells.moment("made"), null, cells["device"], cells["place"], cells.flag("edited"))
        val kind = cells.word("kind", kinds) ?: Photo.Kind.PHOTO
        val deleted = cells.moment("deleted")
        val moment = cells["at"]?.let { anchors.at(it, cells.block.ref) }
        problems.addAll(moment?.problemsOrEmpty().orEmpty())
        val asset = cells.asset("asset")
        val phone = cells.phone(phones)
        if (asset == null || phone == null) return null
        val photo = Photo(asset, phone, cells["album"], kind, cells["burst"], deleted = deleted)
        val said = facts.takeIf { PictureFacts.Field.entries.any(it::records) }
        return BoundPhotos.Row(photo, said, moment?.getOrNull(), cells.block)
    }

    /** The sheet reads its facts by file. Two rows of one file cannot say two things. */
    private fun copyFault(
        row: BoundPhotos.Row,
        facts: Map<AssetId, PictureFacts>,
    ): Problem? {
        val asset = row.photo.asset
        if (row.facts == facts[asset]) return null
        return row.fault(
            "$asset has other facts in another row, a copy that lost or changed its facts needs its own file",
        )
    }

    /** The same file in a conversation: made before it was sent, and nothing else said there. */
    private fun messageFault(row: BoundPhotos.Row): Problem? {
        val made = row.facts?.made ?: return null
        for (image in art.filter { row.photo.asset.value in it.assets }) {
            val line = "line ${image.item.ref.line}"
            val sent = anchors.tree.resolved.times[image.item.ref]
            if (sent != null && sent < made) {
                return row.fault(
                    "made = ${row["made"]} is later than the message that sends it, $line at ${sent.clock}",
                )
            }
            val taken = image.taken
            if (taken != null && taken != made.clock.format()) {
                return row.fault("made = ${row["made"]}, but [[art]] for $line says taken = $taken, say it once")
            }
        }
        return null
    }

    private operator fun BoundPhotos.Row.get(key: String): String? = block[key]
}
