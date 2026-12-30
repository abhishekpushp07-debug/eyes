package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable
import studio.surfaces.film.FilmPlugin
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A real session asks twice about the wall in the north, and once about one that differs in nothing but its name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of an invented wall.
internal class WallQuestionTest {
    private val north = WallSample.wrong().wall
    private val gap = north.span.starts.let { SpanTarget(it + 15, it + 18, "north") }

    @Test
    fun aClockThatWasSetRightStaysRightAtTheNextQuestionAboutThisWallAndNoOther() =
        asked { answer ->
            assertEquals(NOTHING, clock())
            repeat(4) { act("1 min 00 s back") }
            tap(lane("Stairs").boundsInRoot.center)
            assertEquals("4 min 00 s back" to "Stairs", clock() to front())
            answer(0)
            assertTrue(nodes().any { "Where does he go" in it.said })
            assertEquals("4 min 00 s back" to "Yard", clock() to front(), "his work stays, his view begins anew")
            act("As it is")
            assertEquals(NOTHING, clock(), "and as it is means as the camera had it")
            repeat(3) { act("1 min 00 s back") }
            answer(1)
            assertTrue(nodes().any { "And in the south" in it.said })
            assertEquals(NOTHING, clock())
        }

    private fun FilmPhone.lane(name: String) =
        nodes().single { it.config.getOrNull(SemanticsProperties.Selected) != null && name in it.said }

    private fun FilmPhone.clock() = lane("Gate").config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun FilmPhone.front() =
        listOf("Yard", "Stairs", "Corridor", "Gate").single { lane(it).config[SemanticsProperties.Selected] }

    private fun FilmPhone.act(name: String) {
        val actions = lane("Gate").config[SemanticsActions.CustomActions]
        val move = assertNotNull(actions.singleOrNull { it.label == name }, "no $name in ${actions.map { it.label }}")
        assertTrue(move.action())
        turn()
    }

    private fun asked(play: FilmPhone.((Int) -> Unit) -> Unit) =
        VirtualDirector(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack(), clock, dispatcher = queue)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val send = { intent: Intent ->
                session.intent(intent)
                time.advanceUntilIdle()
            }
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat)).forEach(send)
            val plugin = FilmPlugin(session, FakeVideoEngine(SystemClock::uptimeMillis, 0), nobody) { null }
            filmPhone(content = {
                val frame by session.state.collectAsState()
                frame.interaction?.let { plugin.Surface(SurfaceRequest("film", it), quiet) }
            }) {
                play { question ->
                    send(Intent.Play(Input.Submit(question, gap.copy(lane = if (question < 2) "north" else "south"))))
                    turn(3)
                }
            }
        }

    private val quiet =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = Unit

            override fun choose(optionIndex: Int) = Unit

            override fun dismiss() = Unit
        }

    private val nobody =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = error(LIST)
        }

    private val self = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val thread =
        ThreadDef(ThreadId("notes"), "Notes", ThreadKind.CHAT, "Notes", AppId("chat"), listOf(self.id))
    private val chat = OpContext.InThread(thread.id)
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(self), listOf(thread)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    private fun pack(): EpisodePack {
        val asks =
            listOf("north" to "What did nobody see?", "north" to "Where does he go?", "south" to "And in the south?")
        val tables: Map<String, JsonObject> =
            mapOf(
                "films" to FilmTable.TABLE.encode(WallSample.films),
                "walls" to WallTable.TABLE.encode(WallTable(listOf(north, north.copy(id = "south")))),
            )
        return EpisodePack(
            PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2026, 3, 4), ""),
            listOf(Op.Enter(chat)) + asks.indices.map(Op::Ask) + Op.Lock("", true),
            asks.map { (wall, prompt) ->
                val right = OptionDef("This", result = ChoiceResult.RIGHT, targets = listOf(gap.copy(lane = wall)))
                InteractionDef(Presentation.TOOL, "film", Resolution.COMMIT, prompt, null, listOf(right))
            },
            direction =
                tables +
                    asks.withIndex().associate { (index, ask) ->
                        "choice.${index + 1}" to buildJsonObject { put("artifact", "wall(${ask.first})") }
                    },
        )
    }

    private companion object {
        const val NOTHING = ""
    }
}

private const val LIST = "the list was asked for"
