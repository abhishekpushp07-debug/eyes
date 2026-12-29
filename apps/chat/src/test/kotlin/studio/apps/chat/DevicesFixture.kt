package studio.apps.chat

import studio.engine.director.Pace
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.DeviceName
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.ui.phone.plugin.AppRoute

/** The player's account is open on a tablet, was open on a laptop, and an app may read. The story asks about both. */
@Suppress("MagicNumber") // Places in a story of four ops, and an evening.
internal class DevicesFixture(
    private val names: Map<String, DeviceName> = NAMES,
    private val rules: List<WatchRule> = RULES,
    private val asked: Boolean = true,
) {
    private val evening = StoryInstant(StoryDate(2028, 11, 9), StoryClock(1093))
    private val options =
        listOf(
            OptionDef("Log it out", flags = listOf(FlagId("OUT"))),
            OptionDef("No more reading", flags = listOf(FlagId("SHUT"))),
            OptionDef(LEAVE, flags = listOf(FlagId("LEFT"))),
        )
    private val others = listOf(OptionDef("Tea"), OptionDef("Soup"))
    private val next = ask("Tea or soup?", others)
    private val question = if (asked) ask("What do you do with them?", options) else next
    val title = ChannelFixture().title
    val list = AppRoute(AppId("chat"))
    val pack: EpisodePack =
        EpisodePack(
            ArtworkEpisode().pack.header,
            listOf(
                Op.Enter(OpContext.InThread(ChannelFixture.TOVE_CHAT)),
                Op.Say(ChannelFixture.TOVE, Body.Text("Is the boat empty?"), evening),
                Op.Say(ChannelFixture.TOVE, Body.Text("Only until Sunday."), evening + 20L),
                Op.Ask(0),
                Op.Ask(1),
                Op.Lock("Done", true),
            ),
            listOf(question, next),
            direction =
                DeviceNames.TABLE.run { mapOf(name to encode(DeviceNames(names))) } +
                    WatchTable.TABLE.run { mapOf(name to encode(WatchTable(rules))) },
        ).withHashes()

    private fun ask(
        prompt: String,
        options: List<OptionDef>,
    ) = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, prompt, null, options)

    fun evening(): MediaSession = started(title, pack, Pace.INSTANT)

    companion object {
        const val LEAVE = "Leave it as it is"
        private val ME = ContactId("player")

        private fun rule(
            id: String,
            way: WatchWay = WatchWay.LINKED,
            given: String? = null,
            until: Int? = null,
        ) = WatchRule(id, ME, ME, listOf(ChannelFixture.TOVE_CHAT), way, until = until, given = given?.let(::unless))

        private fun unless(flag: String) = checkNotNull(FlagExpr.parse("-$flag").getOrNull())

        /** The app stands first in the file and last on the page. */
        val RULES =
            listOf(
                rule("ticket", WatchWay.GRANTED, "SHUT"),
                rule("laptop", until = 2),
                rule("tablet", given = "OUT"),
            )
        val NAMES =
            mapOf(
                "ticket" to DeviceName("Halt", "reads your texts"),
                "tablet" to DeviceName("SM-T510", "Norrby"),
                "laptop" to DeviceName("Laptop of the harbour office with a long name", "Third desk by the window"),
            )
    }
}
