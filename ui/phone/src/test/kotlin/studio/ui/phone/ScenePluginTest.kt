package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.ScenePlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ScenePluginTest {
    private val source =
        NoticeProgram(
            listOf(
                Op.Enter(OpContext.InScene),
                Op.Narrate(listOf("Outside.")),
                Op.Narrate(listOf("Inside.")),
                Op.Ask(ASK),
            ),
            follow = true,
        )

    /** While its room is open a phase draws the scene and asks what is asked in it. Before and after the phone does. */
    @Test
    fun anOpenRoomDrawsTheSceneAndItsQuestion() {
        source.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val room = Room(owner)
            val phone =
                PhoneInstallation(
                    owner,
                    source.title,
                    Plugins(emptyList(), listOf(Card), listOf(room)),
                    time.clock,
                ) { None }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                view.settleShell(SETTLE)
                assertEquals(
                    ASK,
                    owner.state.value.interaction
                        ?.index,
                )
                assertTrue("The room asks: Wait" in view.shellText())
                assertFalse("Inside." in view.shellText())
                val answer =
                    view.shellNodes().single {
                        it.config
                            .getOrNull(
                                SemanticsActions.OnClick,
                            )?.label == "answer"
                    }
                assertTrue(answer.config[SemanticsActions.OnClick].action?.invoke() == true)
                time.advanceUntilIdle()
                view.settleShell(SETTLE)
                assertNull(owner.state.value.interaction)
            }
        }
    }

    @Test
    fun withoutARoomThePhoneAsksItself() {
        source.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val phone = PhoneInstallation(owner, source.title, Plugins(emptyList(), listOf(Card)), time.clock) { None }
            withShell({ StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                view.settleShell(SETTLE)
                assertTrue(view.shellText().any { "Wait" in it })
                assertFalse("The room asks: Wait" in view.shellText())
            }
        }
    }

    private class Room(
        private val owner: TitleSession,
    ) : ScenePlugin {
        override fun open(frame: SessionState): String = "The room"

        @Composable
        override fun Scene(
            covered: Boolean,
            hurry: () -> Unit,
        ) {
            val frame by owner.state.collectAsState()
            Column {
                val asked = frame.interaction ?: return@Column BasicText("The room is quiet")
                BasicText("The room asks: ${asked.prompt}")
                Tappable("answer") { owner.intent(Intent.Play(Input.Choose(asked.index, ASK))) }
            }
        }
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private object None : PlaybackServices {
        override fun close(): Unit = Unit
    }

    private companion object {
        const val ASK = 0
        const val SETTLE = 48
    }
}

@Composable
private fun Tappable(
    label: String,
    act: () -> Unit,
) = BasicText(
    label,
    Modifier.clickable(onClickLabel = label, onClick = act),
)
