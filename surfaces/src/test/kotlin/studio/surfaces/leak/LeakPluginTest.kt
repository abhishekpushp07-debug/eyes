package studio.surfaces.leak

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.script.model.LexKeys
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The question of `p61`, asked in its own evening: she wrote two hours to two people, and one of them comes back. */
@Suppress("MagicNumber") // Answers and pages, counted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LeakPluginTest {
    private val taken = mutableListOf<Target>()
    private var lists = 0
    private val list =
        object : SurfacePlugin {
            override val kind = "list"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) {
                lists += 1
            }
        }

    private fun ToolSession.show(
        plugin: SurfacePlugin,
        play: SpokenScreen.() -> Unit,
    ) {
        val request = SurfaceRequest("leak", checkNotNull(state.interaction))
        val host =
            object : SurfaceHost<Target> {
                override fun submit(target: Target) {
                    taken += target
                    play(Input.Submit(index, target))
                }

                override fun choose(optionIndex: Int) = error("There is no list of options")

                override fun dismiss() = Unit
            }
        spokenScreen({ inEnglish { plugin.Surface(request, host) } }, play)
    }

    @Test
    fun heLaysItGoesAwayComesBackAndNamesTheOneWhoHadTheWords() {
        ToolSession("p61").use { phone ->
            phone.toTheLeak()
            val plugin = LeakPlugin(phone.session, phone.title, list)
            phone.show(plugin) {
                val mine = nodes().filter { it.clickable && ME in it.description }.map { it.description }
                assertEquals(listOf("Bea, 18:20", "Ivo, 18:24"), mine.map { it.substringBefore(ME) })
                nodes().first { it.clickable && it.description == mine.first() }.activate()
                assertTrue(nodes().any { it.description.startsWith(mine.first()) && BOTH in it.description })
            }
            phone.show(plugin) {
                assertTrue(nodes().any { BOTH in it.description }, "The strip lies where he left it")
                assertEquals(emptyList(), taken, "Nothing has been said yet")
                pick("Bea")
                pick(english.text(LexKeys.DECISION_CONFIRM))
            }
            assertEquals(listOf<Target>(ContactTarget(ContactId("bea"))), taken)
            assertEquals(0, lists)
        }
    }

    @Test
    fun theOneHeNamesInTheMiddleOfALineIsTakenAfterIt() {
        ToolSession("p61").use { phone ->
            phone.toTheLeak()
            phone.show(LeakPlugin(phone.session, phone.title, list)) {
                pick("Bea")
                phone.busy {
                    pick(english.text(LexKeys.DECISION_CONFIRM))
                    assertEquals(emptyList(), taken)
                }
                nodes()
                assertEquals(listOf<Target>(ContactTarget(ContactId("bea"))), taken)
            }
        }
    }

    private fun ToolSession.toTheLeak() {
        while (step.block == Block.NeedsSend || choice.tool != "leak") {
            play(if (step.block == Block.NeedsSend) Input.Send else Input.Choose(index, 0))
        }
    }

    @Test
    fun withoutASentenceTheQuestionStaysAList() {
        ToolSession("p61").use { phone ->
            while (phone.step.block == Block.NeedsSend) phone.play(Input.Send)
            phone.show(LeakPlugin(phone.session, phone.title, list)) { nodes() }
            assertTrue(lists > 0)
        }
    }

    private companion object {
        const val ME = ": "
        const val BOTH = "In both: Before the lorries wake up."
    }
}
