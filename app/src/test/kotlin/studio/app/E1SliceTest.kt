package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target

@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FrameApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
)
internal class E1SliceTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun firstRight() = journey(SliceRoute.BEST)

    @Test fun otherRegion() = journey(SliceRoute.OTHER)

    @Test fun voiceAndSecondChance() = journey(SliceRoute.SECOND_CHANCE)

    @Test fun allEngineOutcomes() {
        val episode = EpisodeOne()
        SliceRoute.entries.forEach { route -> episode.simulate(route) }
    }

    private fun journey(route: SliceRoute) {
        SlicePlayer(frames).use { player ->
            val subject = player.episode
            StrictJourney().use {
                player.boot()
                player.playEpisodeOne(route, subject)
            }
        }
        SliceAudio.verifyClosed()
    }
}

internal fun SlicePlayer.playEpisodeOne(
    route: SliceRoute = SliceRoute.BEST,
    subject: EpisodeOne = episode,
    onEnded: SlicePlayer.() -> Unit = {},
): SliceTwin {
    val plan = subject.simulate(route)
    val twin = SliceTwin(subject.title, plan.pack)
    val tracker = SliceSignals(this)
    tracker.observe()
    plan.inputs.forEach { input ->
        reachDecision()
        settle(BOUNDARY)
        val before = state.committedInputs
        check(before == twin.inputs.size)
        act(plan.pack, input)
        advanceUntil("commit $before") { state.committedInputs > before || state.lastRejection != null }
        check(state.lastRejection == null && state.committedInputs == before.inc()) { "Input rejected at $before" }
        twin.apply(input)
        check(session.debugHash() == twin.hash) { "World differs after input $before" }
        settle(AFTER_COMMIT)
    }
    reachDecision()
    settle(BOUNDARY)
    check(state.status == SessionStatus.EPISODE_ENDED && state.view.ended)
    check(state.director.ending?.text == (plan.pack.ops.last() as Op.Lock).text)
    check(state.interaction == null && state.view.offers.isEmpty())
    check(session.debugHash() == plan.hash)
    tracker.verify(route, plan)
    onEnded()
    finishEpisode()
    return twin
}

internal fun SlicePlayer.act(
    pack: EpisodePack,
    input: Input,
) {
    when (input) {
        Input.Send -> {
            tap("send", "Send")
        }

        is Input.Choose -> {
            choose(pack, input)
        }

        is Input.Present -> {
            proof(pack, input.pin)
        }

        is Input.Act -> {
            chat((input.target as Target.Thread).id)
        }

        is Input.PinIt -> {
            val thread =
                pack.interactions
                    .flatMap { it.options }
                    .flatMap { it.targets }
                    .filterIsInstance<Target.Thread>()
                    .single()
            chat(thread.id)
            saveOffer(thread.id, input.pin)
        }

        is Input.Fill -> {
            commitDay(pack, input)
        }

        else -> {
            error("No interface action for ${input.javaClass.simpleName}")
        }
    }
}

private fun SlicePlayer.choose(
    pack: EpisodePack,
    answer: Input.Choose,
) {
    val prompt = checkNotNull(state.interaction)
    check(prompt.index == answer.interaction)

    fun label() = prompt.options.single { it.index == answer.option }.label
    when (prompt.tool) {
        "clock" -> {
            press("intro", nodes().single { it.action() != null })
            settle(OPEN_TOOL)
            select("tool", label())
        }

        "compare" -> {
            comparePhoto(pack, answer)
        }

        "search" -> {
            searchMessage(pack, answer)
        }

        else -> {
            tap("decision", label())
        }
    }
}

private const val OPEN_TOOL = 26
private const val BOUNDARY = 15
private const val AFTER_COMMIT = 12

internal fun SlicePlayer.finishEpisode() {
    val owner = session
    val action = title.lexicon["episode.continue"]?.takeIf { it.isNotBlank() } ?: "Continue"

    fun button() = nodes().firstOrNull { n -> n.action() != null && n.labels().any { it.endsWith(action) } }
    advanceUntil("ending") { button() != null }
    settle()
    press("ending", checkNotNull(button()))
    advanceUntil("return") { owner.state.value.status == SessionStatus.CLOSED && host.title.value == null }
    settle()
    check(activity.isFinishing || host.state.value is RootState.Hub)
}
