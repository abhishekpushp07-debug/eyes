package studio.app

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.kernel.Rng
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures

internal const val FIRST_LATER = 2
internal const val SEASON_LENGTH = 6
private const val LIMIT = 150
private const val SEED = 2503L

private const val FIFTH = 5
private const val PRICE = 1
private const val SWITCH = 2
private const val SIGN = 8
private const val SECOND_SWITCH = 10
private const val SECOND_OPTION = 1
private const val THIRD_OPTION = 2

internal enum class SeasonPath(
    val opening: SliceRoute = SliceRoute.BEST,
    val selections: Map<Int, Int> = emptyMap(),
) {
    FIRST_RIGHT,
    SEEDED,
    CUE(SliceRoute.STAY_AND_CUE, mapOf(PRICE to SECOND_OPTION)),
    UNSIGNED(selections = mapOf(SIGN to THIRD_OPTION)),
    SWITCH_MISSED(
        selections = mapOf(SWITCH to SECOND_OPTION, SIGN to THIRD_OPTION, SECOND_SWITCH to SECOND_OPTION),
    ),
}

internal class SeasonPlans(
    private val episode: EpisodeOne,
    private val path: SeasonPath,
) {
    private val random = path == SeasonPath.SEEDED
    private val remaining = path.selections.toMutableMap()
    private var rng = Rng(SEED)
    private val folder = "build/titles/${referenceId().value}/s1"
    val plans =
        buildList<SliceTwin> {
            add(episode.simulate(path.opening))
            for (number in FIRST_LATER..SEASON_LENGTH) {
                val carry = checkNotNull(last().step.world.result).carry
                add(readEpisode(number, carry))
            }
            check(remaining.isEmpty()) { "Unreached selections in $path" }
        }

    private fun readEpisode(
        number: Int,
        carry: Carry,
    ): SliceTwin {
        val bytes = Fixtures.bytes("$folder/e0$number.pack")
        val pack = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
        val twin = SliceTwin(episode.title, pack, carry)
        repeat(LIMIT) {
            if (twin.done) return twin
            val next =
                when (val block = twin.step.block) {
                    Block.NeedsSend -> Input.Send
                    is Block.NeedsPage -> pack.fillPage(block.page)
                    is Block.NeedsChoice -> overrideChoice(twin, block.interaction) ?: choice(twin, block.interaction)
                    else -> error("No action in episode $number at ${twin.inputs.size}")
                }
            twin.apply(next)
        }
        error("Episode $number exceeded the input limit")
    }

    private fun overrideChoice(
        twin: SliceTwin,
        index: Int,
    ): Input? {
        if (twin.pack.header.episode != FIFTH) return null
        val selected = remaining.remove(index) ?: return null
        val ask = twin.pack.interactions[index]
        check(ask.present != Presentation.PROOF && selected in ask.options.indices)
        return Input.Choose(index, selected)
    }

    private fun choice(
        twin: SliceTwin,
        index: Int,
    ): Input {
        val ask = twin.pack.interactions[index]
        val world = twin.step.world
        val used = world.pending.attempt(index)
        val options = ask.options.withIndex().filter { it.index !in used.tried }
        val available =
            if (random) {
                val (shuffled, next) = rng.shuffled(options)
                rng = next
                shuffled
            } else {
                options.sortedBy { it.value.result.ordinal }
            }
        for ((id, option) in available) {
            if (!random && option.result == ChoiceResult.WRONG) continue
            if (ask.present != Presentation.PROOF) return Input.Choose(index, id)
            val key = option.pins.firstOrNull { it in world.inventory && it !in used.pins }
            if (key != null) return Input.Present(index, key)
        }
        error("No option for episode ${twin.pack.header.episode} question $index")
    }
}

// Use only published rows, including option outcomes. DeferredFeaturesTest mounts a sample for every kind.
internal fun SlicePlayer.checkKinds() {
    val view = state.view
    val destinations =
        title.cast.threads.map { OpContext.InThread(it.id) } +
            title.manifest.apps.map { OpContext.InApp(it.id) } + OpContext.InScene
    val rows = destinations.flatMap { view.items(it) }
    val pills = rows.filterIsInstance<Item.Pill>().map { it.event }
    val messages = rows.filterIsInstance<Item.Bubble>()
    val extra = pills.filter { it.kind !in EVENTS }
    check(extra.isEmpty()) { "Unreviewed event kind in episode ${state.episode.episode}" }
    for (row in messages) {
        val media = row.body as? Body.Media ?: continue
        check(media.kind in MEDIA) { "Unreviewed media kind in episode ${state.episode.episode}" }
    }
    val selected = TRACKED_EVENTS.associateWith { kind -> pills.count { it.kind == kind } }
    System.out.appendLine(
        "episode=${state.episode.episode} publishedEvents=${pills.size} " +
            "publishedMessages=${messages.size} selectedPublishedEventsByKind=$selected",
    )
}

private val MEDIA = setOf("photo", "voice")
private val TRACKED_EVENTS = setOf("app.notice", "draft.deleted", "typing.start")
private val EVENTS =
    TRACKED_EVENTS +
        setOf(
            "perm.request",
            "group.added",
            "group.left",
            "group.created",
            "group.joined",
            "card",
            "typing.stop",
            "ledger.open",
            "ledger.synced",
            "presence.seen",
            "reminder",
            "call.missed",
            "ride.update",
            "group.removed",
            "msg.delayed",
            "ride.shared",
            "recorder.on",
            "msg.media",
            "recorder.off",
            "msg.deleted",
            "presence.online",
            "banners",
            "msg.private",
            "call.dialing",
            "call.ended",
            "email",
        )
