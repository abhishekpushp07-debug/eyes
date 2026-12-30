package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.ConversationFaces
import studio.engine.query.InteractionView
import studio.engine.query.Watch
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.Words
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.channel.ChannelPlugin
import studio.surfaces.channel.ChannelWay
import studio.surfaces.channel.WayFace
import studio.surfaces.channel.channelSheet
import studio.surfaces.channel.rows
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WORDS = "The spare key is under the third pot on the jetty. The dead lemon tree."
private const val PROMPT = "Tell Tove where the spare key is."
private const val HERE = "Tove, online, and online again, Talk"

/** The evening of the fixture up to the question about the key. Tove is there, and so is the laptop that is not hers. */
internal class KeyEvening : AutoCloseable {
    val phone = ToolSession("p53")
    val chat = Target.Thread(ThreadId("chat"))
    val sms = Target.Thread(ThreadId("sms"))
    val told = ContactTarget(ContactId("tove"))

    init {
        while (phone.step.block == Block.NeedsSend || phone.choice.tool != "channel") {
            phone.play(if (phone.step.block == Block.NeedsSend) Input.Send else Input.Choose(phone.index, LAST))
        }
    }

    fun face(title: TitlePack = phone.title): WayFace {
        val faces = ConversationFaces(title, phone.session, null)
        return WayFace { way, last ->
            when (way) {
                is Target.Thread -> faces.Conversation(way.id, last)
                is ContactTarget -> faces.Person(way.id, last)
                else -> Unit
            }
        }
    }

    override fun close() = phone.close()

    private companion object {
        /** The quiet option of every earlier question: the laptop stays open. */
        const val LAST = 1
    }
}

@Suppress("MagicNumber") // Three rows, counted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelSheetTest {
    private val taken = mutableListOf<Target>()
    private val open = mutableStateOf(true)
    private val cards = mutableListOf<String>()

    private val card =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) {
                cards += request.interaction.prompt
            }
        }

    private fun KeyEvening.show(
        question: InteractionView = checkNotNull(phone.state.interaction),
        title: TitlePack = phone.title,
        play: SpokenScreen.() -> Unit,
    ) {
        val plugin = ChannelPlugin(phone.session, title, card, face(title))
        val host =
            object : SurfaceHost<Target> {
                override fun submit(target: Target) {
                    taken += target
                    phone.play(Input.Submit(phone.index, target))
                }

                override fun choose(optionIndex: Int) = error("There is no list of options")

                override fun dismiss() {
                    open.value = false
                }
            }
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                StudioTheme { if (open.value) plugin.Surface(SurfaceRequest("channel", question), host) }
            }
        }, play)
    }

    private fun SpokenScreen.buttons() = nodes().filter { it.clickable }.map { it.description }

    @Test
    fun eachRowSaysWhatItsOwnHeaderSays() {
        KeyEvening().use { evening ->
            evening.show {
                assertEquals(listOf(HERE, "Tove, Texts", "Tove, In person"), buttons())
                val all = nodes().map { listOf(it.label, it.description).filter(String::isNotEmpty).joinToString() }
                assertEquals(
                    listOf(PROMPT, HERE, "Tove, Texts", "Tove, In person", WORDS),
                    all.filter(String::isNotEmpty),
                    "and nothing else is said on this page",
                )
                assertEquals(PROMPT, nodes().single { SemanticsProperties.Heading in it.config }.label)
            }
        }
    }

    @Test
    fun oneTapTakesThatWayAndASecondNone() {
        for (index in 0..2) {
            KeyEvening().use { evening ->
                val way = listOf(evening.chat, evening.sms, evening.told)[index]
                evening.show {
                    val row = nodes().filter { it.clickable }[index]
                    row.activate()
                    row.activate()
                    assertEquals(listOf(way), taken)
                    assertEquals(3, buttons().size, "the page stays as it was while it closes")
                    assertTrue(cards.isEmpty())
                }
            }
            taken.clear()
        }
    }

    @Test
    fun theWayHeTakesInTheMiddleOfALineIsTakenAfterIt() {
        KeyEvening().use { evening ->
            evening.show {
                evening.phone.busy {
                    nodes().filter { it.clickable }[1].activate()
                    assertEquals(emptyList(), taken)
                }
                assertEquals(3, buttons().size)
                assertEquals(listOf<Target>(evening.sms), taken)
            }
        }
    }

    @Test
    fun whoeverGoesBackHasSaidNothing() {
        KeyEvening().use { evening ->
            val asked = evening.phone.state
            evening.show {
                assertEquals(3, buttons().size)
                open.value = false
                assertTrue(buttons().isEmpty())
                open.value = true
                assertEquals(3, buttons().size)
            }
            assertEquals(asked, evening.phone.state)
            assertTrue(taken.isEmpty())
        }
    }

    @Test
    fun aQuestionWithoutWordsIsAskedOnTheCard() {
        KeyEvening().use { evening ->
            val other =
                checkNotNull(
                    evening.phone.state.interaction,
                ).let { it.copy(index = it.index.dec(), prompt = "Later?") }
            evening.show(other) {
                assertTrue(buttons().isEmpty())
                assertEquals("Later?", cards.last())
            }
        }
    }

    /** The card would be empty here: a question whose every answer is a way has no list of options. */
    @Test
    fun aConversationWhoseAppIsNotOnThisPhoneKeepsItsRow() {
        KeyEvening().use { evening ->
            val cast = evening.phone.title.cast
            val moved = cast.threads.map { if (it.id == evening.sms.id) it.into(AppId("letters")) else it }
            evening.show(title = evening.phone.title.copy(cast = Cast(cast.contacts, moved))) {
                assertEquals(listOf(HERE, "Tove", "Tove, In person"), buttons())
                nodes().filter { it.clickable }[1].activate()
                assertEquals<List<Target>>(listOf(evening.sms), taken)
                assertTrue(cards.isEmpty())
            }
        }
    }

    private fun ThreadDef.into(app: AppId) = ThreadDef(id, written, kind, title, app, members)

    @Test
    fun aNumberTheChatsMaskIsMaskedInPersonToo() {
        KeyEvening().use { evening ->
            val cast = evening.phone.title.cast
            val number = Contact(evening.told.id, "+00 000 000 412", kind = ContactKind.UNKNOWN_NUMBER)
            val people = cast.contacts.map { if (it.id == number.id) number else it }
            evening.show(title = evening.phone.title.copy(cast = Cast(people, cast.threads))) {
                val inPerson = buttons().single { it.endsWith("In person") }
                assertTrue(inPerson.none(Char::isDigit), inPerson)
            }
        }
    }

    @Test
    fun longWordsLeaveTheUpperHalfToTheWays() {
        KeyEvening().use { evening ->
            val long = List(40) { WORDS }.joinToString(" ")
            val ways = listOf(evening.chat, evening.sms, evening.told).map { ChannelWay(it, "Here") }
            spokenScreen({
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    channelSheet(PROMPT, long, ways, evening.face()) {}
                }
            }) {
                val field = nodes().single { it.label == long }.boundsInRoot
                assertEquals(ShotConfig.PhoneTall.heightDp / 2f, field.height, 1f, "the lower half and no more")
                val rows = nodes().filter { it.clickable }.map { it.boundsInRoot }
                assertEquals(3, rows.size)
                assertTrue(rows.all { it.height > 0f && it.bottom <= field.top }, "$rows above $field")
            }
        }
    }

    @Test
    fun theRowsKeepTheWritersOrderAndNobodyUnknownGetsOne() {
        KeyEvening().use { evening ->
            val ways =
                persistentListOf(
                    evening.told,
                    Target.Thread(ThreadId("nowhere")),
                    evening.sms,
                    ContactTarget(ContactId("nobody")),
                    evening.chat,
                )
            val rows = Watch.Channel(0, WORDS, ways).rows(evening.phone.title, "Here")
            assertEquals(listOf(evening.told, evening.sms, evening.chat), rows.map { it.target })
            assertEquals(listOf("Here", "Texts", "Talk"), rows.map { it.last })
        }
    }
}
