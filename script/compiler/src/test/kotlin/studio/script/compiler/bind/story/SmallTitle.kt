package studio.script.compiler.bind.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createParentDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One invented episode of two people and a found phone, compiled from text inside a test. */
internal class SmallTitle(
    script: String,
    bindings: String = "",
    files: String? = null,
) {
    val source: TitleSource
    val tree: SeasonTree
    val lowered: LoweredEpisode
    val anchors: Anchors

    init {
        val folder = Files.createTempDirectory("small-title")
        try {
            folder.file("title.toml", TITLE)
            folder.file("cast.toml", CAST)
            folder.file("seasons/s1/e1.story", script.trimIndent() + "\n")
            folder.file("seasons/s1/e1.bind.toml", bindings)
            files?.let { folder.file("files.toml", it) }
            val read = ManifestReader.read(folder)
            source = assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
            tree = Binder.bind(source, SeasonAssembler.assemble(source, source.manifest.seasons.single()))
            assertEquals(emptyList(), tree.problems)
            anchors = Anchors(tree, tree.episodes.single(), source.fileDeclarations().getOrNull())
            val result = Lowering.lower(source, tree, tree.episodes.single())
            lowered = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        } finally {
            @OptIn(ExperimentalPathApi::class)
            folder.deleteRecursively()
        }
    }

    private fun Path.file(
        name: String,
        text: String,
    ) = resolve(name).createParentDirectories().writeText(text)
}

internal val twoPhones =
    PhonesTable(
        listOf(
            Device(PhoneId("mine"), ContactId("ash"), listOf(ThreadId("nell"))),
            Device(PhoneId("found"), ContactId("kit"), listOf(ThreadId("kit-nell"))),
        ),
    )

/** Rows of tables that the shared schema does not know yet. */
internal fun rows(text: String): Map<String, List<BindingBlock>> {
    val path = Files.createTempFile("rows", ".bind.toml")
    try {
        path.writeText(text.trimIndent())
        val toml = assertNotNull(TomlSource.read(path).getOrNull())
        return toml.data.mapValues { (table, values) ->
            (values as JsonArray).mapIndexed { index, row ->
                BindingBlock(row as JsonObject, SourceRef("e1.bind.toml", toml.line("$table[$index]")))
            }
        }
    } finally {
        Files.delete(path)
    }
}

private const val TITLE = """
id = "small"
name = "Small"
version = 1
engineApi = 1
locale = "en"
blurb = "A found phone."
[[seasons]]
id = "s1"
name = "One"
episodes = [{id="e1", number=1, file="e1.story", name="First"}]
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
