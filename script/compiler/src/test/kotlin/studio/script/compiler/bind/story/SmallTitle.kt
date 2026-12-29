package studio.script.compiler.bind.story

import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bindSeason
import studio.script.compiler.checkBoundSeason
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
 * episodes, [files] everything that lies beside them, by path.
 */
@Suppress("MagicNumber")
internal fun smallTitle(
    scripts: List<String>,
    files: Map<String, String>,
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
            folder.file("seasons/s1/e${index + 1}.story", text.trimIndent() + "\n")
        }
        files.forEach { (path, text) -> folder.file(path, text.trimIndent() + "\n") }
        val read = ManifestReader.read(folder)
        val source = assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
        val tree = bindSeason(source, source.manifest.seasons.single(), false)
        val bound = checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)))
        val played = bound.copy(episodes = bound.episodes.map { it.withHands() })
        return finishSeasons(source, listOf(played), listOf(WriterTable(PhonesTable.TABLE))).single()
    } finally {
        @OptIn(ExperimentalPathApi::class)
        folder.deleteRecursively()
    }
}

internal val CheckedSeason.errors: List<Problem> get() = problems.filter { it.severity == Severity.ERROR }

/**
 * Until the compiler knows how a writer hands a phone over: the line `* PHONE found kit` does it here, and each episode
 * begins with Ash's own phone.
 */
private fun LoweredEpisode.withHands(): LoweredEpisode {
    val ops =
        pack.ops.map { op ->
            val words = hand.matchEntire((op as? Op.Narrate)?.beats?.first().orEmpty())?.destructured ?: return@map op
            val (phone, holder) = words
            Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone, "holder" to holder)))
        }
    return copy(
        pack = pack.run { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction) },
        tables = tables.with(PhoneTurns.TABLE, PhoneTurns(PhoneId("mine"), ContactId("ash"))),
    )
}

private val hand = Regex("PHONE (.+) (.+)")

private fun Path.file(
    name: String,
    text: String,
) = resolve(name).createParentDirectories().writeText(text)

/** `book/phones.toml` of the invented title. */
internal const val PHONES = """
[[devices]]
id = "mine"
owner = "ash"
threads = ["nell"]
[[devices]]
id = "found"
owner = "kit"
threads = ["kit-nell"]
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
id = "ash"
name = "Ash"
aliases = ["ME"]
kind = "ME"
[[contacts]]
id = "nell"
name = "Nell"
[[contacts]]
id = "kit"
name = "Kit"
[[threads]]
id = "nell"
written = "Nell"
title = "Nell"
kind = "CHAT"
host = "chat"
members = ["ash", "nell"]
[[threads]]
id = "kit-nell"
written = "Kit and Nell"
title = "Nell"
kind = "GROUP"
host = "chat"
members = ["ash", "kit", "nell"]
[[threads]]
id = "old"
written = "ARCHIVE · Old"
title = "Old"
kind = "ARCHIVE"
host = "chat"
members = ["ash", "nell"]
preexisting = true
"""
