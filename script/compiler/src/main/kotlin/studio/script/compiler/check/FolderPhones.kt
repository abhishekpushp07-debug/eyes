package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.model.story.PhonesTable

/**
 * In a title with several phones every folder of files.toml says on which one it lies. One that nobody names would lie on the
 * first, and the player would hold its papers too early and on the wrong phone. A draft hears of it, a release stops.
 */
internal fun folderPhones(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    release: Boolean,
): List<Problem> {
    // A file with a fault is told of by itself. Without one the phones follow from the notes of the script.
    val read = seasons.firstOrNull()?.books?.of(PhonesTable.TABLE)
    val devices =
        (if (PhonesTable.TABLE.name in source.book) read?.value?.devices else source.phones?.devices).orEmpty()
    val files = source.fileDeclarations().getOrNull()
    if (devices.size <= ONE || files == null) return emptyList()
    val named = devices.flatMapTo(mutableSetOf()) { it.folders }
    val severity = if (release) Severity.ERROR else Severity.WARNING
    val phones = devices.joinToString { it.id.value }
    return files.folders.withIndex().filter { it.value.id !in named }.map { (row, folder) ->
        val message =
            "No phone has the folder '${folder.id}', so it would lie on the first one. " +
                "Write folders = [\"${folder.id}\"] in book/phones.toml, under the [[phone]] on which it lies: " +
                "$phones."
        Problem(ProblemCode.BIND_PHONE_INVALID, severity, message, files.ref("folder[$row].id"))
    }
}

private const val ONE = 1
