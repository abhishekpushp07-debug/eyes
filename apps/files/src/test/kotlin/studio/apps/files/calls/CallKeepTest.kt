package studio.apps.files.calls

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import studio.apps.files.playing
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The paper in a phone that is being played, with the one save the notebook and the line read from. */
internal class CallKeepTest {
    @Test
    fun fourRowsAreKeptInOneActAndLetGoInAnother() =
        title.playing(pack).use { run ->
            val paper = sixtyCalls
            run.director.intent(Intent.Focus(OpContext.InApp(FILES.id)))
            run.advanceUntilIdle()
            val touched = persistentListOf(Cell(LAST, NUMBER_CELL))
            val state = { CallState(touched, paper.kept(run.kept())) }
            run.act(CallAct.Keep(persistentListOf(paper.target(LAST))))
            assertEquals(persistentSetOf(LAST), paper.kept(run.kept()))
            run.act(assertNotNull(paper.keepLeft(state())))
            assertEquals(setOf("7", "18", "41", "59"), run.kept().map { "${it.number}" }.toSet())
            run.act(assertNotNull(paper.keepLeft(state())))
            assertEquals(emptyList(), run.kept())
        }

    private fun VirtualDirector<TitleSession, SessionState>.kept() = director.state.value.viewState.player.rowPins

    private fun VirtualDirector<TitleSession, SessionState>.act(act: CallAct.Keep) {
        scope.launch { director.keep(act) }
        advanceUntilIdle()
    }
}

private val FILES = AppDef(AppId("files"), "files", "Files")
private const val QUESTION = 0
private val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(FILES))
private val season = SeasonId("s")
private val log = FileContent.Log("shop", FileOrigin(season, ONE))
private val title =
    TitlePack(
        manifest,
        Cast(listOf(Contact(ContactId("self"), "Me", kind = ContactKind.ME)), emptyList()),
        emptyMap(),
        CatalogEntry.from(manifest),
        emptyMap(),
        emptyMap(),
        false,
        files =
            FileDirectory(
                listOf(FileFolder("box", "Box")),
                listOf(FileDef(FILE, FileDetails("box", "Calls", DATE), log, FileVisibility.Always)),
            ),
    )
private val pack =
    EpisodePack(
        PackHeader(manifest.id, season, ONE, "", DATE, ""),
        listOf(Op.Enter(OpContext.InApp(FILES.id)), Op.Ask(QUESTION)),
        listOf(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Go on")))),
        direction =
            mapOf("log.shop" to json(sixtyCalls.rows.map { "out ${it.cells[NUMBER_CELL]} 0:41 ${it.cells[TOWER]}" })),
    )
