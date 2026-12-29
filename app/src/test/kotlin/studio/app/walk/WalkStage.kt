package studio.app.walk

import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.robolectric.RuntimeEnvironment
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.InterruptionApp
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.titleLexicon
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import studio.testkit.Fixtures

/** The app with one title installed, and a disc that outlives its process. A crew names its own title in one line. */
internal abstract class WalkApp(
    val title: TitleId,
) : InterruptionApp() {
    override fun source() = TestPacks(listOf(title))
}

/** The title of `-Dstudio.walk`, or the practice title. */
internal class NamedWalkApp : WalkApp(System.getProperty("studio.walk")?.let(::TitleId) ?: MINI_ID)

/** Opens the app on that title and gives a [Walk] everything it needs. */
internal class WalkStage(
    private val frames: ActivityFrames,
) : AutoCloseable {
    val player: SlicePlayer = SlicePlayer(frames)
    private val id = (RuntimeEnvironment.getApplication() as WalkApp).title
    private val installed = TestPacks(listOf(id)).installed(id)
    private val glass = RobolectricGlass(frames, player, ::leap, WalkCamera()::take)

    /** The whole season on [road], each episode from what the one before has left. */
    fun season(road: Road = Road.Best): List<WalkPlan> {
        val episodes =
            installed.manifest.seasons
                .first()
                .episodes
                .map { episode(it.number) }
        return episodes
            .drop(
                ONE,
            ).runningFold(WalkPlan.of(installed, episodes.first(), road)) { plan, next -> plan.next(next) }
    }

    /** One evening after the other, as a player has them: the ending, the library, and back into the title. */
    fun play(
        plans: List<WalkPlan>,
        hands: Hands = Hands.standard,
        atStop: List<AtStop> = emptyList(),
    ) {
        for (plan in plans) {
            walk(hands, atStop).play(plan)
            leave()
            atStop.forEach { it.end(plan) }
        }
    }

    /** Into the title from wherever the app stands. */
    fun walk(
        hands: Hands = Hands.standard,
        atStop: List<AtStop> = emptyList(),
    ): Walk {
        player.advanceUntil("catalog") { player.host.startup.value != null }
        if (player.host.state.value !is RootState.InTitle) {
            if (player.host.detail.value ==
                null
            ) {
                glass.press(glass.await("the title in the library") { button(installed.manifest.name) })
            }
            glass.press(glass.await("the way into the title") { button("Play") ?: button("Continue") })
        }
        player.advanceUntil("the phone") {
            player.host.state.value is RootState.InTitle &&
                player.host.title.value != null
        }
        return Walk(glass, titleLexicon(player.title.lexicon), hands, atStop) { player.session }
    }

    /** The button at the end of an episode, and the moment until the save is closed. */
    private fun leave() {
        val button =
            titleLexicon(player.title.lexicon).snapshot()["episode.continue"]?.takeIf { it.isNotBlank() } ?: "Continue"
        glass.press(
            glass.await("the way out of the ending") {
                shown.firstOrNull { Can.PRESS in it.can && it.words.any { word -> word.endsWith(button) } }
            },
        )
        player.advanceUntil("the library") { player.host.title.value == null }
    }

    private fun episode(number: Int): EpisodePack {
        val path = "build/titles/${id.value}/s1/e${number.toString().padStart(DIGITS, '0')}.pack"
        return checkNotNull(PackCodec.V1.decode(Fixtures.bytes(path)).getOrNull())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun leap(ms: Long) = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(ms)

    override fun close() = player.close()

    private companion object {
        const val ONE = 1
        const val DIGITS = 2
    }
}
