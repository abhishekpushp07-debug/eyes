package studio.surfaces.field

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.Field
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Degree
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scenes on a real session: what the player gives is what the story gets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Counts of pictures and answers.
internal class FieldPluginTest {
    private val words = Words.of("en")
    private val gate = GateSample.watch.clip.value
    private val sights = GateSample.watch.sights
    private val picture = Order(listOf(Order.Move(gate, sights.first().frame.toString())))
    private val window = FieldTruth.Window(sights.first().frame, sights[1].frame - 1, Degree.CLEAN)
    private val watch =
        evening(FieldScene(GateSample.watch, FieldTruth.Watch(listOf(window))), Order(emptyList()), picture)

    @Test
    fun theKeptPictureReachesTheStory() =
        watch.play { phone ->
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            layDown()
            assertEquals(listOf<Target>(picture.target()), phone.sent)
            assertNull(phone.run.state.interaction)
        }

    @Test
    fun theWatchRunsByItself() =
        watch.play { phone ->
            advance(LATER)
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            layDown()
            val second = Order(listOf(Order.Move(gate, sights[1].frame.toString())))
            assertEquals(listOf<Target>(second.target()), phone.sent)
        }

    @Test
    fun aBusyPhoneGetsTheAnswerAgain() =
        watch.play { phone ->
            phone.busy = true
            layDown()
            assertEquals(1, phone.sent.size)
            assertTrue(phone.run.state.interaction != null)
            phone.busy = false
            phone.run.session.intent(Intent.SetPace(Pace.NORMAL))
            phone.run.time.advanceUntilIdle()
            nodes()
            assertEquals(List<Target>(2) { Order(emptyList()).target() }, phone.sent)
            assertNull(phone.run.state.interaction)
        }

    @Test
    fun aLookIntoAChatCostsNoPictureAndGivesNoneBack() =
        watch.play { phone ->
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            phone.open = false
            assertTrue(nodes().none { it.clickable })
            phone.open = true
            val left = GateSample.watch.shots - 1
            assertTrue(nodes().any { it.label == words.text(P65Words.LEFT, "count" to left.toString()) })
        }

    @Test
    fun aWalkGoesOnlyWhereTheEngineLeadsAndEndsInTheStory() {
        val order = Order(listOf(Order.Move("stall", "cloth.near"), Order.Move("bridge", "over.near")))
        evening(StreetSample.scene, order).play { phone ->
            assertTrue(nodes().none { it.label == "Down the steps" })
            for (way in listOf("Into the cloth market", "Over the bridge")) {
                pick(way)
                pick(words.text(P65Words.NEAR))
                pick(words.text(P65Words.GO))
            }
            assertTrue(phone.sent.isEmpty())
            pick(words.text(P65Words.ON))
            nodes()
            assertEquals(listOf<Target>(order.target()), phone.sent)
            assertNull(phone.run.state.interaction)
        }
    }

    @Test
    fun aQuestionWithoutItsSceneGoesToTheCard() =
        evening(
            null,
            picture,
        ).play { assertEquals(listOf(CARD), nodes().map { it.label }.filter(String::isNotEmpty)) }

    private fun SpokenScreen.layDown() {
        pick(words.text(P65Words.DOWN))
        pick(words.text(P65Words.YES))
        nodes()
    }

    private fun evening(
        scene: FieldScene?,
        vararg orders: Order,
    ): (EpisodePack) -> EpisodePack =
        { pack ->
            val options =
                orders.mapIndexed {
                    index,
                    order,
                    ->
                    OptionDef("Road $index", targets = listOf(order.target()))
                }
            val question = InteractionDef(Presentation.TOOL, Field.KIND, Resolution.COMMIT, "Now?", null, options)
            val tables =
                scene
                    ?.let {
                        mapOf(
                            Field.KIND to FieldTable.TABLE.encode(FieldTable(mapOf(0 to it))),
                        )
                    }.orEmpty()
            EpisodePack(
                pack.header,
                listOf(Op.Ask(0), Op.Lock("End", true)),
                listOf(question),
                tables = tables,
            ).withHashes()
        }

    private fun ((EpisodePack) -> EpisodePack).play(play: SpokenScreen.(Phone) -> Unit) =
        ToolSession(this).use { run ->
            val phone = Phone(run)
            spokenScreen({ fieldDesk { phone.page() } }) { play(phone) }
        }

    private companion object {
        const val CARD = "The card"
        const val LATER = 21_000L
    }

    /** Shows the question while it is open, and passes an answer on unless it is busy. */
    private class Phone(
        val run: ToolSession,
    ) : SurfaceHost<Target> {
        val sent = mutableListOf<Target>()
        var busy = false
        var open by mutableStateOf(true)
        private val request = SurfaceRequest(Field.KIND, checkNotNull(run.state.interaction))
        private val plugin = fieldSurface(run.session, FieldMemory(), Card, { null }, { null })

        @Composable
        fun page() {
            if (open) plugin.Surface(request, this)
        }

        override fun submit(target: Target) {
            sent.add(target)
            if (!busy) run.play(Input.Submit(request.interaction.index, target))
        }

        override fun choose(optionIndex: Int) = error("A scene has no list of options")

        override fun dismiss() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(CARD)
    }
}
