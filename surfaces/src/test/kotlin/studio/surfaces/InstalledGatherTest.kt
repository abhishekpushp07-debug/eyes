package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChatPlugins
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.surfaces.cross.CrossPlugin
import studio.surfaces.search.ConversationFixture
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InstalledGatherTest : ConversationFixture() {
    private val room = ThreadDef(ThreadId("two"), "Team", ThreadKind.GROUP, "Team", chat.host, listOf(sender.id))
    private val question = OpContext.InThread(room.id)
    private val words = Lexicons.defaults

    @Test
    fun anotherChatsMessageAndItsWholeConversationReturnOneRemovableChipWithoutAnAnswer() {
        val title = title().copy(cast = Cast(listOf(player, sender), listOf(chat, room)))
        val header = PackHeader(title.manifest.id, SeasonId("s"), FIRST, "", date, "")
        playing(title, episode(header)).use { time ->
            val session = time.director
            session.intent(Intent.View(ViewState(route = "app/" + room.host.value, openThread = room.id)))
            session.intent(Intent.Focus(question))
            time.advanceUntilIdle()
            val before = session.state.value
            check(before.interaction?.context == question && before.committedInputs == NONE)
            val seq =
                before.view
                    .items(context)
                    .single()
                    .seq
            val card = sessionCard(session, emptySet())
            val board = Board(CrossPlugin(session, card))
            val plugins = Plugins(ChatPlugins.forTitle(title), listOf(card, board))
            val phone = PhoneInstallation(session, title, plugins, time.clock) { Services }
            spokenScreen({ StoryPhone(phone, { null }, {}, {}) }) {
                pick(CROSS)
                collect("${chat.title} · $TERM") { board.links.message(chat.id, seq) }
                collect(chat.title) { board.links.offer(Target.Thread(chat.id)) }
                time.advanceUntilIdle()
                val after = session.state.value
                check(after.committedInputs == NONE && after.lastRejection == null)
                check(after.interaction == before.interaction)
            }
        }
    }

    private fun SpokenScreen.collect(
        text: String,
        offer: () -> (() -> Boolean)?,
    ) {
        val empty = numbered(words.text(LexKeys.EVIDENCE_ATTACH))
        val label = words.text(LexKeys.DECISION_CONFIRM)
        pick(empty)
        check(nodes().none { it.label == label })
        val use = checkNotNull(offer())
        check(use() && !use())
        val board = nodes()
        check(offer() == null)
        val chip = numbered(text)
        check(board.single { it.label == chip }.clickable)
        val confirm = board.single { it.label == label }
        check(confirm.config.getOrNull(SemanticsProperties.StateDescription) == text)
        custom(words.text(LexKeys.EVIDENCE_REMOVE))
        val cleared = nodes()
        check(cleared.single { it.label == empty }.clickable && cleared.none { it.label == chip })
    }

    private fun numbered(text: String) =
        words.text(LexKeys.ARGUMENT_NUMBERED, "index" to FIRST.toString(), "text" to text)

    private fun episode(header: PackHeader): EpisodePack {
        val ops =
            listOf(
                Op.Enter(context),
                Op.Say(sender.id, Body.Text(TERM), at),
                Op.Enter(question),
                Op.Ask(NONE),
                Op.Lock("", true),
            )
        val message = OptionDef("Message", targets = listOf(Target.Message(chat.id, TERM)))
        val thread = OptionDef("Conversation", targets = listOf(Target.Thread(chat.id)))
        val ask = InteractionDef(Presentation.TOOL, CROSS, Resolution.RETRY, "Evidence", null, listOf(message, thread))
        val direction = mapOf("choice.${ops.indexOfFirst { it is Op.Ask }}" to JsonObject(emptyMap()))
        return EpisodePack(header, ops, listOf(ask), direction = direction)
    }

    /** Observe the installed offer used by the chat actions. Leave pinning and attachment to the phone and board. */
    private class Board(
        private val cross: CrossPlugin,
    ) : SurfacePlugin {
        override val kind = cross.kind
        lateinit var links: ArgumentOffers

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            val offers = checkNotNull(LocalArgumentLinks.current)
            SideEffect { links = offers }
            cross.Surface(request, host)
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private companion object {
        const val CROSS = "cross"
        const val FIRST = 1
        const val NONE = 0
    }
}
