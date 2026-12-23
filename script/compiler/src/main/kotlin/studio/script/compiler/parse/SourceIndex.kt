package studio.script.compiler.parse

import studio.kernel.Diagnostics
import studio.kernel.Problem
import studio.kernel.SourceRef

public fun RawEpisode.sourceRef(item: RawItem): SourceRef = SourceRef(file, item.line)

public fun RawEpisode.sourceRef(option: RawOption): SourceRef = SourceRef(file, option.line)

/** Retained by the front end for diagnostic rendering. */
internal class SourceIndex(
    scripts: Map<String, String>,
) {
    private val sources = scripts.filterKeys(::seasonScript).mapValues { (_, text) -> text.lines() }

    fun render(problems: List<Problem>): String =
        Diagnostics.render(
            problems.map { problem ->
                val ref = problem.ref
                if (ref != null && ref.column == null && line(ref.file, ref.line) != null) {
                    problem.copy(ref = ref.copy(column = 1))
                } else {
                    problem
                }
            },
            ::line,
        )

    private fun line(
        file: String,
        number: Int,
    ): String? = sources[file]?.getOrNull(number.dec())

    private fun seasonScript(file: String): Boolean {
        val path = file.split('/', '\\')
        return path.size >= 3 && path.first() == "seasons" &&
            path.none { it.isEmpty() || it == "." || it == ".." || it.equals("builders", ignoreCase = true) } &&
            (file.endsWith(".story") || file.endsWith(".txt"))
    }
}
