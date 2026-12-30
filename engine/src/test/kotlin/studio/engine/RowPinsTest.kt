package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.files.canKeepRows
import studio.engine.files.editRows
import studio.engine.query.hasPinRoom
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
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
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He has narrowed a call record to a few rows and takes them with one touch. */
internal class RowPinsTest {
    private val files = AppDef(AppId("files"), "files", "Files")
    private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(files))
    private val date = StoryDate(YEAR, ONE, ONE)
    private val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", date, "")
    private val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
    private val later = FileVisibility.Granted(PinId("later"), header.season)
    private val four = persistentListOf(row(ONE), row(TWO), row(THREE), row(PLAYER_PIN_LIMIT))

    @Test
    fun fourRowsAreKeptDroppedAndKeptAgainInOneActEach() =
        reading { session ->
            val frame = session.state.value
            val kept = frame.edited(session, four, true)
            assertEquals(four, kept.rows())
            assertEquals(emptyList(), kept.edited(session, four, false).rows())
            assertEquals(four, kept.edited(session, four, false).edited(session, four, true).rows())
        }

    /** The paper may have gone with a new version of the story. What he kept from it he can still let go. */
    @Test
    fun onlyTheRowsHeLetsGoAreGoneAndEvenThoseOfAPaperThatIsNotThere() =
        reading { session ->
            val gone = row(ONE).copy(file = HIDDEN)
            val player = ViewState.Player(rowPins = four.adding(gone))
            val kept = session.state.value.copy(viewState = ViewState(player))
            assertEquals(four, kept.edited(session, listOf(gone), false).rows())
            assertEquals(four.drop(ONE) + gone, kept.edited(session, four.take(ONE), false).rows())
        }

    @Test
    fun rowsThatAreThereAlreadyAreNotCountedTwice() =
        reading { session ->
            val one = session.state.value.edited(session, listOf(row(TWO)), true)
            val twice = one.edited(session, four + four, true)
            assertEquals(four.size, twice.rows().size)
            assertNull(twice.editRows(session.papers(), four, true))
            assertNull(session.state.value.editRows(session.papers(), four, false))
            assertNull(session.state.value.editRows(session.papers(), emptyList(), true))
        }

    @Test
    fun fourRowsTakeFourPlacesAndOnePlaceTooFewRefusesAllFour() =
        reading { session ->
            val full = session.state.value.with(places = PLAYER_PIN_LIMIT - four.size)
            val kept = full.edited(session, four, true)
            assertFalse(kept.hasPinRoom())
            assertEquals(four, kept.rows())
            val fuller = session.state.value.with(places = PLAYER_PIN_LIMIT - THREE)
            assertNull(fuller.editRows(session.papers(), four, true))
            assertEquals(THREE, fuller.edited(session, four.take(THREE), true).rows().size)
            // One of the four is there already, so three places are enough.
            val begun =
                session.state.value
                    .with(
                        places = PLAYER_PIN_LIMIT - four.size,
                    ).edited(session, four.take(ONE), true)
            assertEquals(four, begun.edited(session, four, true).rows())
            assertEquals(emptyList(), kept.edited(session, four, false).rows())
        }

    @Test
    fun oneRowThatIsNotThereRefusesTheOthersToo() =
        reading { session ->
            val frame = session.state.value
            for (wrong in listOf(row(ONE).copy(file = HIDDEN), row(PLAYER_PIN_LIMIT.inc()), row(NONE))) {
                assertNull(frame.editRows(session.papers(), four + wrong, true), "$wrong")
                assertFalse(session.canKeepRows(frame, four.adding(wrong)))
            }
        }

    /** The screen asks before it offers, and only the frame on the screen may ask. */
    @Test
    fun theOfferIsForTheFrameOnTheScreen() =
        reading { session ->
            assertTrue(session.canKeepRows(session.state.value, four))
            assertFalse(session.canKeepRows(session.state.value.copy(), four))
        }

    @Test
    fun aSaveFromBeforeTheRowsLoadsWithNone() {
        val old = Json.decodeFromString<ViewState>("""{"route":"files","player":{"linePins":[]}}""")
        assertEquals(emptyList(), old.player.rowPins)
    }

    private fun row(number: Int) = LogRowTarget(CALLS, number)

    private fun SessionState.rows(): List<LogRowTarget> = viewState.player.rowPins

    private fun TitleSession.papers() = checkNotNull(revealedFiles(state.value))

    private fun SessionState.edited(
        session: TitleSession,
        rows: List<LogRowTarget>,
        saved: Boolean,
    ) = copy(viewState = checkNotNull(editRows(session.papers(), rows, saved)))

    /** So many places of the notebook are taken by lines of papers. */
    private fun SessionState.with(places: Int): SessionState {
        val lines = List(places) { Target.Line(AssetId("notes"), it.inc()) }.toPersistentList()
        return copy(viewState = ViewState(ViewState.Player(linePins = lines)))
    }

    private fun catalog(): TitlePack {
        val details = FileDetails("box", "Calls", date)
        val log = FileContent.Log("calls", FileOrigin(header.season, ONE))
        val papers = listOf(FileDef(CALLS, details, log, FileVisibility.Always), FileDef(HIDDEN, details, log, later))
        return TitlePack(
            manifest,
            Cast(listOf(me), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("box", "Box")), papers),
        )
    }

    private fun reading(test: (TitleSession) -> Unit) {
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("A")))
        val rows = List(PLAYER_PIN_LIMIT) { "{\"time\":\"12:00\",\"text\":\"Out\"}" }
        val table = Json.parseToJsonElement("{\"rows\":$rows}").jsonObject
        val ops = listOf(Op.Ask(NONE), Op.Lock("End", true))
        val pack = EpisodePack(header, ops, listOf(question), direction = mapOf("log.calls" to table))
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, catalog(), pack, clock, dispatcher = worker)
            },
            { it.state },
        ).use { run ->
            run.director.intent(Intent.Unlock())
            run.director.intent(Intent.Focus(OpContext.InApp(files.id)))
            run.advanceUntilIdle()
            test(run.director)
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val YEAR = 2030
        val CALLS = AssetId("calls")
        val HIDDEN = AssetId("hidden")
    }
}
