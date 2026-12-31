package studio.script.compiler.bind.story

import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.CompileOptions
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bindSeason
import studio.script.compiler.checkBoundSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.finishSeasons
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.assertNotNull

/**
 * An invented title of a few people and a found phone, compiled whole from texts inside a test. [scripts] are its
 * episodes, [files] everything that lies beside them, by path. A [release] says what is held back until it is settled.
 */
@Suppress("MagicNumber")
internal fun smallTitle(
    scripts: List<String>,
    files: Map<String, String>,
    release: Boolean = false,
): CheckedSeason {
    val folder = Files.createTempDirectory("small-title")
    try {
        val episodes =
            scripts.indices.joinToString {
                """{id="e${it + 1}", number=${it + 1}, file="e${it + 1}.story"}"""
            }
        folder.file("title.toml", "$TITLE[[seasons]]\nid = \"s1\"\nname = \"One\"\nepisodes = [$episodes]\n")
        folder.file("cast.toml", CAST)
        scripts.forEachIndexed {
            index,
            text,
            ->
            folder.file("seasons/s1/e${index + 1}.story", text.told("book/phones.toml" in files) + "\n")
        }
        files.forEach { (path, text) -> folder.file(path, text.trimIndent() + "\n") }
        val season = checkedTitle(folder)
        return if (release) season.copy(problems = releaseProblems(folder)) else season
    } finally {
        @OptIn(ExperimentalPathApi::class)
        folder.deleteRecursively()
    }
}

/** The first season of the title in [folder], with every check of the gate. */
internal fun checkedTitle(folder: Path): CheckedSeason {
    val read = ManifestReader.read(folder)
    val source = assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
    val tree = bindSeason(source, source.manifest.seasons.single(), false)
    val bound = checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)))
    return finishSeasons(source, listOf(bound)).single()
}

private fun releaseProblems(folder: Path): List<Problem> {
    val source = assertNotNull(ManifestReader.read(folder).getOrNull())
    return Emitter.prepare(source, CompileOptions(release = true)).compilation.problems
}

internal val CheckedSeason.errors: List<Problem> get() = problems.filter { it.severity == Severity.ERROR }

/** With `book/phones.toml` an episode begins with Ash's own phone, said in the line below its title, unless that line names another one. Without the file nobody hands one over. */
internal fun String.told(phones: Boolean): String {
    val text = trimIndent()
    val title = text.substringBefore("\n")
    return when {
        !phones -> text.replace(Regex("# PHONE: .+\n"), "")
        text.startsWith("$title\n# PHONE:") -> text
        else -> text.replaceFirst(title, "$title\n# PHONE: Ash")
    }
}

private fun Path.file(
    name: String,
    text: String,
) = resolve(name).createParentDirectories().writeText(text)

/** `book/phones.toml` of the invented title. Ash has a phone, so at the desk it is the desk that holds the other one. */
internal const val PHONES = """
[[phone]]
id = "mine"
owner = "ash"
[[phone]]
id = "found"
owner = "kit"
guests = ["desk"]
"""

private const val TITLE = """
id = "small"
name = "Small"
version = 1
engineApi = 1
locale = "en"
blurb = "A found phone."
[vocab]
me = "ME"
tools = { UNLOCK="unlock", FIND="search" }
unknownToken = "unsure"
appNames = ["Files"]
replyPrompts = ["Reply"]
saidWords = ["you"]
actionWords = ["read"]
[[apps]]
id = "chat"
kind = "chat"
label = "Chats"
[[apps]]
id = "files"
kind = "files"
label = "Files"
[phone]
owner = "Ash"
"""

private const val CAST = """
[[contacts]]
id = "me"
name = "ME"
kind = "ME"
[[contacts]]
id = "ash"
name = "Ash"
[[contacts]]
id = "nell"
name = "Nell"
[[contacts]]
id = "kit"
name = "Kit"
[[contacts]]
id = "desk"
name = "Desk"
[[threads]]
id = "mine-nell"
written = "Nell"
title = "Nell"
kind = "CHAT"
host = "chat"
members = ["ash", "nell"]
[[threads]]
id = "found-both"
written = "Kit and Nell"
title = "Nell"
kind = "GROUP"
host = "chat"
members = ["ash", "kit", "nell"]
[[threads]]
id = "mine-old"
written = "ARCHIVE · Old"
title = "Old"
kind = "ARCHIVE"
host = "chat"
members = ["ash", "nell"]
preexisting = true
"""
