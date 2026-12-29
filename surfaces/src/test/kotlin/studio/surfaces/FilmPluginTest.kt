package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.filmQuestion
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.FilmTable
import studio.surfaces.film.FilmPlugin
import studio.surfaces.film.KeptLook
import studio.surfaces.film.kept
import studio.testkit.VirtualDirector
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.coroutines.ContinuationInterceptor

/** A real session asks about a film that a message has shown, and the page is what a phone would open for it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmPluginTest {
    private val given = mutableListOf<Target>()
    private var misses = 0
    private var settle: () -> Unit = {}
    private var open by mutableStateOf(true)
    private val opened = mutableListOf<ClipPlayback>()
    private val shown = mutableSetOf<String>()
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)

    private val host =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) {
                given += target
            }

            override fun choose(optionIndex: Int) = error("nobody chose")

            override fun dismiss() = error("nobody left")
        }

    private val list =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = Text(LIST)
        }

    /** Remembers what was opened. */
    private inner class Watched : VideoEngine by engine {
        override fun open(
            clip: ClipRef,
            role: ClipRole,
        ) = engine.open(clip, role).also(opened::add)
    }

    private fun asked(
        artifact: String = "film(yard)",
        table: FilmTable = FilmTable(listOf(Yard.film)),
        play: FilmPhone.(TitleSession) -> Unit,
    ) = session(pack(artifact, table)).use { time ->
        val session = time.director
        settle = time::advanceUntilIdle
        val plugin =
            FilmPlugin(session, Watched(), list) { name -> Yard.pictures.of(AssetId(name)).also { shown += name } }
        val request = SurfaceRequest(plugin.kind, checkNotNull(session.state.value.interaction))
        filmPhone(content = {
            CompositionLocalProvider(LocalAnswerMiss provides { misses++ }) {
                if (open) plugin.Surface(request, host)
            }
        }) { play(session) }
    }

    private fun FilmPhone.hold(label: String) {
        val at = nodes().single { it.said == label }.boundsInRoot.center
        touch(MotionEvent.ACTION_DOWN, at.x, at.y)
        turn(60)
        touch(MotionEvent.ACTION_UP, at.x, at.y)
        turn()
    }

    private fun FilmPhone.says(words: String) = nodes().any { words in it.said }

    @Test
    fun aWrongMomentLeavesThePageAsItIsAndTheRightOneIsHandedOn() =
        asked {
            assertTrue(says("When does the van come?"))
            opened.single().seekTo(100)
            turn(3)
            hold(MOMENT)
            assertEquals(1 to emptyList<Target>(), misses to given)
            assertEquals(100, opened.single().frame())
            opened.single().seekTo(63)
            turn(3)
            hold(MOMENT)
            assertEquals(1 to listOf<Target>(Moment(Yard.film.id, 63)), misses to given)
        }

    @Test
    fun thePageStaysWhileTheAnswerIsOnItsWay() =
        asked { session ->
            session.intent(Intent.Play(Input.Submit(0, Moment(Yard.film.id, 63))))
            settle()
            turn(3)
            assertNull(session.filmQuestion(session.state.value))
            assertTrue(says("When does the van come?") && says(MOMENT))
            assertEquals(1, opened.size)
        }

    @Test
    fun aVisitToTheConversationClosesTheFilmAndBringsItBackWhereItWas() =
        asked {
            opened.single().seekTo(77)
            opened.single().play()
            turn(30)
            open = false
            turn(3)
            assertNull(nodes().firstOrNull { it.said == MOMENT })
            open = true
            turn(3)
            assertEquals(2, opened.size)
            val frame = opened.last().frame()
            assertTrue("$frame", frame in 87..90)
            assertEquals(PlaybackState.Paused(frame), opened.last().state.value)
            assertNotNull(nodes().single { it.said == MOMENT })
        }

    @Test
    fun twoTakesAreOpenedTogetherAndClosedTogether() =
        asked("film(yard,yard-two)", FilmTable(listOf(Yard.film, Yard.second))) {
            assertEquals(2, opened.size)
            assertTrue("$shown", shown.containsAll(listOf("yard-strip", "yard-two-strip")))
            opened.first().seekTo(63)
            turn(3)
            assertEquals(listOf(63, 126), opened.map { it.frame() })
            hold(MOMENT)
            assertEquals(listOf<Target>(Moment(Yard.film.id, 63)), given)
            open = false
            turn(3)
            assertEquals(listOf(null, null), listOf(ClipRole.MAIN, ClipRole.SECOND).map(engine::at))
        }

    @Test
    fun whatWasKeptIsDrawnOnlyFromWhatHasCome() =
        asked { session ->
            val now = session.state.value
            val yard = Yard.film.id
            assertTrue(now.kept(Moment(yard, 239)) is KeptLook.Frame)
            assertTrue(now.kept(Stretch(yard, 60, 239)) is KeptLook.Part)
            val strange =
                listOf(
                    Moment(yard, 240),
                    Stretch(yard, 60, 240),
                    Moment(Yard.second.id, 5),
                    Stretch(Yard.second.id, 5, 9),
                    SpanTarget(StoryInstant(0), StoryInstant(5), "north"),
                    SpanTarget(StoryInstant(0), StoryInstant(5)),
                )
            assertEquals(strange.map { null }, strange.map(now::kept))
        }

    @Test
    fun aFilmThatCannotBeShownAsksWithItsList() {
        val broken = Yard.film.copy(size = Yard.film.size.copy(fps = 0))
        asked(table = FilmTable(listOf(broken))) { assertTrue(says(LIST)) }
        asked(artifact = "film(nobody)") { assertTrue(says(LIST)) }
        assertEquals(emptyList<Target>(), given)
    }

    private val self = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val other = Contact(ContactId("sender"), "Nia")
    private val thread =
        ThreadDef(ThreadId("nia"), "Nia", ThreadKind.CHAT, "Nia", AppId("chat"), listOf(self.id, other.id))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(self, other), listOf(thread)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )
    private val chat = OpContext.InThread(thread.id)

    private fun pack(
        artifact: String,
        films: FilmTable,
    ): EpisodePack {
        val right = Moment(Yard.film.id, 70, 10)
        val options =
            listOf(
                OptionDef("As it stands there", result = ChoiceResult.RIGHT, targets = listOf(right)),
                OptionDef("Later", result = ChoiceResult.WRONG, targets = listOf(right.copy(frame = 200))),
            )
        val ask =
            InteractionDef(Presentation.TOOL, "film", Resolution.COMMIT, "When does the van come?", null, options)
        val shown = Op.Say(other.id, Body.Media("video", seconds = 10, assets = films.films.map { it.id }))
        return EpisodePack(
            PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2024, 1, 1), ""),
            listOf(Op.Enter(chat), shown, Op.Ask(0), Op.Lock("", true)),
            listOf(ask),
            direction =
                mapOf(
                    "choice.2" to buildJsonObject { put("artifact", artifact) },
                    "films" to FilmTable.TABLE.encode(films),
                ),
        )
    }

    private fun session(pack: EpisodePack) =
        VirtualDirector(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = queue)
            },
            { it.state },
        ).also { time ->
            for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) {
                time.director.intent(intent)
                time.advanceUntilIdle()
            }
        }

    private companion object {
        const val MOMENT = "This moment"
        const val LIST = "the options as a list"
    }
}
