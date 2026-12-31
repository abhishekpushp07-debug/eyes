package studio.apps.chat

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.ui.phone.plugin.AppRoute

/** Five messages, and a laptop that had some of them before somebody's eyes. The row behind them gives it away. */
@Suppress("MagicNumber", "LongParameterList") // Places in a story of ten ops, and what a test wants otherwise.
internal class WatchedConversation(
    from: Int = FIRST,
    until: Int? = HALF,
    line: String = LINE,
    rule: String = "desk",
    third: Body = Body.Text("My left shoe drinks the whole street."),
    /** What else stands there before the row about the laptop. */
    more: List<Op> = emptyList(),
    /** What he has still to say at the end. The evening is not over before that. */
    later: List<Op> = emptyList(),
) {
    private val me = ContactId("player")
    private val tove = ChannelFixture.TOVE
    val chat = ChannelFixture.TOVE_CHAT
    val title: TitlePack = ChannelFixture().title
    private val fields = mapOf("text" to line, "rule" to rule, "thread" to chat.value)
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(chat)),
            Op.Say(tove, Body.Text("Is the boat empty?")),
            Op.Say(me, Body.Text("There is a spare key.")),
            Op.Say(tove, third),
            Op.Say(me, Body.Text("Where are your boots?")),
            Op.Say(tove, Body.Text("At his. With the lamp and the laptop.")),
            *more.toTypedArray(),
            Op.Sys(SysEvent("watch.seen", fields)),
            Op.Say(me, Body.Text("Shut it.")),
            Op.Say(tove, Body.Text("He was there the whole time.")),
            *later.toTypedArray(),
            Op.Lock("Done", true),
        )
    private val rules =
        listOf(WatchRule("desk", ContactId("ona"), tove, listOf(chat), WatchWay.LINKED, from = from, until = until))
    val pack: EpisodePack =
        EpisodePack(
            ArtworkEpisode().pack.header,
            ops,
            direction = WatchTable.TABLE.run { mapOf(name to encode(WatchTable(rules))) },
        ).withAssets(false, third.assets()).withHashes()

    val route = AppRoute(AppId("chat"), chat)

    private fun Body.assets(): List<AssetRef> =
        when ((this as? Body.Media)?.kind) {
            null -> emptyList()
            "voice" -> listOf(AssetRef("clip", "voice", true, op = 3))
            else -> listOf(AssetRef("shelf", "image", true, op = 3))
        }

    /** The player has written twice and the row about the laptop is on the screen. */
    fun given(): MediaSession = started(title, pack, Pace.INSTANT).also { time -> repeat(TWICE) { time.sendNext() } }

    fun pill(time: MediaSession): Item.Pill =
        time.director.state.value.view
            .items(OpContext.InThread(chat))
            .filterIsInstance<Item.Pill>()
            .single()

    companion object {
        const val LINE = "The laptop is awake. Our chat is still open on it."
        const val FIRST = 0
        const val HALF = 4
        private const val TWICE = 2
    }
}

internal fun MediaSession.sendNext() {
    director.intent(Intent.Play(Input.Send))
    advanceUntilIdle()
}
