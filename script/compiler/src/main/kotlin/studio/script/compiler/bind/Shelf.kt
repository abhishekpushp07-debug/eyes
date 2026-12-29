package studio.script.compiler.bind

import studio.kernel.AssetId

/** What a hand can point at beside the clips and the script, as one binding file has it. */
public class Shelf private constructor(
    public val pictures: List<Picture>,
    public val papers: List<Paper>,
) {
    /** [places] are marked on it already, in parts of its width and height. */
    public data class Picture(
        val id: String,
        val alt: String,
        val places: List<Region>,
    )

    /** A paper or a log in the phone's files. [lines] are counted from one, as [Pointed.Paper] does. */
    public data class Paper(
        val id: AssetId,
        val name: String,
        val lines: List<String>,
    )

    internal companion object {
        fun of(scope: TargetScope): Shelf {
            val pictures =
                scope.file.blocks("art").flatMap { art ->
                    val places = art.children("regions").map(BindingBlock::region)
                    art.strings("assets").map { Picture(it, art["alt"].orEmpty(), places) }
                }
            val papers =
                scope.anchors.directory
                    ?.files
                    .orEmpty()
                    .filter { it.link.key in setOf("doc", "log") }
                    .map { Paper(it.id, it.details.name, scope.lines(it.link)) }
            return Shelf(pictures, papers)
        }
    }
}
