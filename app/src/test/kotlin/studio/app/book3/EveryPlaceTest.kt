package studio.app.book3

import studio.app.PluginWiring
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NONE = 0
private const val NUMBER = 1

/** The phone app of a call is P64.17. Until it is here, PluginWiringTest holds the same word. */
private const val WAITING = "calls"

/** The story waits until the player stands where its next line is. A place that no press leads to stops it for good. */
internal class EveryPlaceTest {
    /** A scene is a screen of its own, and the story opens it by itself. */
    private fun EpisodePack.places(): Set<OpContext> {
        val found = mutableSetOf<OpContext>()
        var here: OpContext = OpContext.InScene
        for (op in ops) {
            when (op) {
                is Op.Enter -> here = op.context
                is Op.Say, is Op.Sys, is Op.Narrate, is Op.Ask -> found += here
                else -> Unit
            }
        }
        return found - OpContext.InScene
    }

    /** The line of a contact without a conversation of its own is played by the app of the calls. */
    private fun Cast.isALine(place: OpContext) =
        contacts.any {
            place ==
                OpContext.InThread(ThreadId("call-${it.id.value}"))
        }

    private fun TitlePack.leadsTo(
        place: OpContext,
        kinds: Set<String>,
    ): Boolean {
        val app =
            when (place) {
                is OpContext.InApp -> place.id
                is OpContext.InThread -> cast.threads.firstOrNull { it.id == place.id }?.host
                else -> null
            } ?: return cast.isALine(place)
        return manifest.apps.any { it.id == app && it.kind in kinds + WAITING }
    }

    private fun TitlePack.episodes(folder: File): List<EpisodePack> =
        manifest.seasons.flatMap { season ->
            val packs =
                folder
                    .resolve(season.id.value)
                    .listFiles()
                    .orEmpty()
                    .sorted()
            packs.mapNotNull { file ->
                val number =
                    PACK
                        .matchEntire(file.name)
                        ?.groupValues
                        ?.get(NUMBER)
                        ?.toInt() ?: return@mapNotNull null
                val expected = PackExpectation(manifest.id, SeasonId(season.id.value), number, cast)
                checkNotNull(PackReader.read(file.readBytes(), expected).getOrNull()) { file.path }
            }
        }

    private fun title(folder: File): TitlePack {
        val id = checkNotNull(TitleId.of(folder.name).getOrNull())
        val pack = PackReader.readTitle(folder.resolve("title.pack").readBytes(), id)
        return checkNotNull(pack.getOrNull()) { folder.path }
    }

    @Test
    fun everyPlaceOfEveryTitleCanBeReachedOnThePhone() {
        val folders =
            Fixtures
                .repoRoot()
                .resolve("build/titles")
                .toFile()
                .listFiles()
                .orEmpty()
                .filter { it.resolve("title.pack").isFile }
                .sorted()
        assertTrue(folders.any { it.name == "p53" }, "run compileTitles first")
        var seen = NONE
        val lost =
            folders.flatMap { folder ->
                val title = title(folder)
                val kinds =
                    PluginWiring
                        .build(title)
                        .apps.keys
                        .toSet()
                title.episodes(folder).flatMap { episode ->
                    val places = episode.places().also { seen += it.size }
                    places
                        .filterNot {
                            title.leadsTo(
                                it,
                                kinds,
                            )
                        }.map { "${folder.name} e${episode.header.episode}: $it" }
                }
            }
        assertTrue(seen > folders.size, "only $seen places in ${folders.size} titles")
        assertEquals(emptyList(), lost)
    }

    private companion object {
        val PACK = Regex("""e(\d+)\.pack""")
    }
}
