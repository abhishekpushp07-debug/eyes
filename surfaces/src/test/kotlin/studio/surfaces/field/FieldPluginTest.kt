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
import studio.surfaces.ToolStorage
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
        fieldEvening(FieldScene(GateSample.watch, FieldTruth.Watch(listOf(window))), Order(emptyList()), picture)

    @Test
    fun theKeptPictureReachesTheStory() =
        watch.play { phone ->
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            layDown(phone)
            assertEquals(listOf<Target>(picture.target()), phone.sent)
            assertNull(phone.run.state.interaction)
        }

    @Test
    fun theWatchRunsByItself() =
        watch.play { phone ->
            advance(LATER)
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            layDown(phone)
            val second = Order(listOf(Order.Move(gate, sights[1].frame.toString())))
            assertEquals(listOf<Target>(second.target()), phone.sent)
        }

    @Test
    fun aBusyPhoneGetsTheAnswerAgain() =
        watch.play { phone ->
            phone.busy = true
            layDown(phone)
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
            phone.settle(this)
            phone.open = false
            assertTrue(nodes().none { it.clickable })
            phone.open = true
            val left = GateSample.watch.shots - 1
            assertTrue(nodes().any { it.label == words.text(P65Words.LEFT, "count" to left.toString()) })
        }

    /** Not only the order: the unit he has just picked up, and the form he reads in. */
    @Test
    fun whatHeHasInHisHandIsThereAfterALookIntoAChat() =
        fieldEvening(HouseSample.scene, HouseSample.clean).play { phone ->
            fun away() {
                phone.settle(this)
                phone.open = false
                nodes()
                phone.open = true
            }
            nodes().first { it.clickable && it.label == "Two" }.activate()
            away()
            nodes().first { it.clickable && it.label.startsWith("side door") }.activate()
            assertTrue(nodes().any { it.label == "Two at the side door, Four stays here, Six stays here" })
            pick(words.text(P65Words.TEXT))
            away()
            assertTrue(nodes().none { it.clickable && it.label == "Two" }, "the plan is back")
            pick(words.text(P65Words.ORDER))
            away()
            pick(words.text(P65Words.SEND))
        }

    @Test
    fun aWalkGoesOnlyWhereTheEngineLeadsAndEndsInTheStory() {
        val order = StreetSample.lost
        fieldEvening(StreetSample.scene, order).play { phone ->
            assertTrue(nodes().none { it.label == "Down the steps" })
            for (way in listOf("Into the cloth market", "Over the bridge")) {
                pick(way)
                pick(words.text(P65Words.NEAR))
                pick(words.text(P65Words.GO))
            }
            assertTrue(phone.sent.isEmpty())
            pick(words.text(P65Words.ON))
            phone.settle(this)
            assertEquals(listOf<Target>(order.target()), phone.sent)
            assertNull(phone.run.state.interaction)
        }
    }

    /** After every step the order lies in the save. Nobody loses one, and nobody gets a picture or a corner back. */
    @Test
    fun aHalfFinishedOrderComesBackAfterANewStart() {
        val walk = fieldEvening(StreetSample.scene, StreetSample.lost)
        val raid = fieldEvening(HouseSample.scene, HouseSample.clean)
        val press: SpokenScreen.() -> Unit = {
            advance(LATER)
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
        }
        restart(watch, press) {
            val left = GateSample.watch.shots - 1
            assertTrue(nodes().any { it.label == words.text(P65Words.LEFT, "count" to left.toString()) })
            // The evening does not begin again for whoever has brought a picture out of it.
            assertTrue(nodes().any { it.label.endsWith(":20") }, "${nodes().map { it.label }}")
        }
        restart(walk, {
            for (word in listOf("Into the cloth market", words.text(P65Words.NEAR), words.text(P65Words.GO))) pick(word)
        }) {
            assertTrue(nodes().any { it.label == "Over the bridge" })
            assertTrue(nodes().none { it.label == "Into the cloth market" })
        }
        restart(raid, {
            for ((unit, door) in listOf("Two" to "front gate", "Four" to "side door")) {
                nodes().first { it.clickable && it.label == unit }.activate()
                nodes().first { it.clickable && it.label.startsWith(door) }.activate()
            }
        }) {
            assertTrue(nodes().any { it.label == "Two at the front gate, Four at the side door, Six stays here" })
        }
    }

    private fun restart(
        evening: (EpisodePack) -> EpisodePack,
        step: SpokenScreen.() -> Unit,
        back: SpokenScreen.() -> Unit,
    ) {
        val storage = ToolStorage()
        evening.play(storage) { phone ->
            step()
            phone.settle(this)
            assertEquals(0, phone.run.state.committedInputs, "the story has not heard of it")
        }
        evening.play(storage) { phone ->
            back()
            assertEquals(0, phone.run.state.committedInputs)
            assertTrue(phone.sent.isEmpty())
        }
    }

    @Test
    fun aQuestionWithoutItsSceneGoesToTheCard() =
        fieldEvening(
            null,
            picture,
        ).play { assertEquals(listOf(FieldPhone.CARD), nodes().map { it.label }.filter(String::isNotEmpty)) }

    private fun SpokenScreen.layDown(phone: FieldPhone) {
        pick(words.text(P65Words.DOWN))
        pick(words.text(P65Words.YES))
        phone.settle(this)
    }

    private companion object {
        const val LATER = 21_000L
    }
}
