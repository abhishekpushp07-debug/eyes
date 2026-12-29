package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.MessageCast
import studio.apps.chat.timeline.TimeMark
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Both people set a message beforehand. Each of them also writes one with their own hand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class SetForLaterUiTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()
    private val people = fixture.cast.contacts.associateBy { it.kind }
    private val player = people.getValue(ContactKind.ME).id
    private val peer = people.getValue(ContactKind.PERSON).id
    private val story =
        listOf(
            Op.Enter(fixture.context),
            Op.Say(peer, Body.Text(TYPED), at(23, 40)),
            Op.Say(peer, Body.Text(THEIRS), at(23, 52), SayMeta(setAt = at(14, 10))),
            Op.Say(player, Body.Text(MINE), at(23, 54), SayMeta(setAt = at(21, 5, day = 13))),
            Op.Say(peer, Body.Media("photo", caption = PHOTO), at(23, 55), SayMeta(setAt = at(23, 50))),
            Op.Say(player, Body.Text(TAPPED), at(23, 56)),
            Op.Say(player, Body.Text("Next")),
            Op.Lock("End", true),
        )
    private val picture = AssetRef("platform", "image", true, "4:3", op = 4)
    private val pack = EpisodePack(fixture.pack.header, story).withAssets(false, listOf(picture)).withHashes()

    @Test
    fun theMarkIsSpokenAndAMessageWithoutItSaysOnlyItsWords() =
        conversation { view, _ ->
            val spoken = view.chatNodes().mapNotNull { it.chatLabel() }.toSet()
            val expected = listOf(TYPED, "$THEIRS\nSent by itself at 23:52", "$MINE\nSent by itself at 23:54", TAPPED)
            assertEquals(expected, expected.filter { it in spoken })
            assertTrue(spoken.any { PHOTO !in it && it.endsWith("23:55\nSent by itself at 23:55") }, spoken.toString())
        }

    @Test
    fun aMessageWithoutTheMarkIsLaidOutAsBefore() =
        conversation { _, graph ->
            val cast = MessageCast(graph.host, thread, player, Color.Blue)
            val rows =
                assertNotNull(graph.host.chatPlayback())
                    .session.state.value.view
                    .items(fixture.context)
                    .filterIsInstance<Item.Bubble>()
            val (plain, later) = listOf(TYPED, THEIRS).map { words -> rows.first { it.body == Body.Text(words) } }
            assertEquals(BubbleInput(plain.seq.toLong(), TYPED, null, "23:40"), cast.input(plain, true))
            assertEquals(TimeMark.SET, cast.input(later, true).mark)
        }

    @Test
    fun theSheetTellsWhenItWasSetOnBothSides() {
        assertEquals(listOf("Sent 14 Mar 2030 · 23:40"), sheet(TYPED))
        assertEquals(listOf("Set at 14:10, 14 Mar 2030", "Sent by itself at 23:52, 14 Mar 2030"), sheet(THEIRS))
        assertEquals(listOf("Set at 21:05, 13 Mar 2030", "Sent by itself at 23:54, 14 Mar 2030"), sheet(MINE))
        assertEquals(listOf("Sent 14 Mar 2030 · 23:56"), sheet(TAPPED))
    }

    @Test
    fun bothSidesInBothPalettesAndTypeSizes() {
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                played { graph ->
                    val config = ShotConfig.PhoneTall.copy(dark = dark, fontScale = scale)
                    graph.capturePassage("chat-later", route, MESSAGES, config) {}
                }
            }
        }
        conversation { view, _ ->
            // A whole phone does not notice a few pixels. This is the mark alone, with its minute.
            val (left, top, right, bottom) = view.messageNode(THEIRS).boundsInRoot
            val size = IntSize((right - left).toInt(), (bottom - top).toInt())
            Bitmap
                .createBitmap(view.captureChat(), left.toInt(), top.toInt(), size.width, size.height)
                .captureInstalled("chat-later-mark", ShotConfig(size.width, size.height))
        }
        conversation { view, _ ->
            view.open(MINE)
            view.captureChat().captureInstalled("chat-later-sheet", ShotConfig.PhoneSmall)
        }
    }

    private val route = AppRoute(thread.host, thread.id)

    private fun sheet(message: String): List<String> {
        lateinit var lines: List<String>
        conversation { view, _ ->
            view.open(message)
            lines = view.chatTexts().filter { it.startsWith("Set ") || it.startsWith("Sent ") }
        }
        return lines
    }

    private fun ComposeView.open(message: String) {
        SemanticDriver(this).hold(message)
        settleChat(SETTLED)
        SemanticDriver(this).tap("Message info")
        settleChat(SETTLED)
        layoutChat()
    }

    private fun conversation(check: (ComposeView, InstalledChat) -> Unit) =
        played { graph ->
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            val small = ShotConfig.PhoneSmall
            withConversation(ChatViewport(small.widthDp, small.heightDp), content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(route, graph.host) }
            }) { view ->
                view.settleChat(SETTLED)
                view.layoutChat()
                assertEquals(MESSAGES, view.chatNodes().count { SemanticsActions.OnLongClick in it.config })
                check(view, graph)
            }
        }

    private fun played(check: (InstalledChat) -> Unit) =
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0)
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .last(),
                ),
            )
            session.intent(Intent.Focus(fixture.context))
            time.advanceUntilIdle()
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            check(InstalledChat(session, fixture.title, pack))
        }

    private fun at(
        hour: Int,
        minute: Int,
        day: Int = 14,
    ) = StoryInstant(StoryDate(2030, 3, day), StoryClock(hour * 60 + minute))

    private companion object {
        const val TYPED = "The gate is open"
        const val THEIRS = "Happy birthday"
        const val MINE = "I am at the station"
        const val PHOTO = "The platform"
        const val TAPPED = "On my way"
        const val MESSAGES = 5
        const val SETTLED = 30
    }
}
