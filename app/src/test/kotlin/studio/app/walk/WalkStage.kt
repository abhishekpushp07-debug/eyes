package studio.app.walk

import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.robolectric.RuntimeEnvironment
import studio.app.ActivityFrames
import studio.app.FrameApp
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

/** The app with one title installed: `-Dstudio.walk=<title>`, or the practice title. */
internal class WalkApp : FrameApp() {
    override fun source() = TestPacks(listOf(title))

    companion object {
        val title: TitleId get() = System.getProperty("studio.walk")?.let(::TitleId) ?: MINI_ID
    }
}

/** Opens the app on that title and gives a [Walk] everything it needs. */
internal class WalkStage(
    private val frames: ActivityFrames,
) : AutoCloseable {
    private val player = SlicePlayer(frames)
    private val glass = RobolectricGlass(frames, player, ::leap, WalkCamera()::take)

    /** The whole season on [road], each episode from what the one before has left. */
    fun season(road: Road = Road.Best): List<WalkPlan> {
        val packs = TestPacks(listOf(WalkApp.title))
        val title = packs.installed(WalkApp.title)
        val episodes =
            title.manifest.seasons
                .first()
                .episodes
                .map { episode(it.number) }
        return episodes
            .drop(
                ONE,
            ).runningFold(WalkPlan.of(title, episodes.first(), road)) { plan, next -> plan.next(next) }
    }

    fun walk(hands: Hands = Hands.standard): Walk {
        val name = TestPacks(listOf(WalkApp.title)).installed(WalkApp.title).manifest.name
        player.advanceUntil("catalog") { player.host.startup.value != null }
        if (player.host.state.value !is RootState.InTitle) {
            glass.press(glass.await("the title in the library") { button(name) })
            glass.press(glass.await("the way into the title") { button("Play") })
        }
        player.advanceUntil("the phone") {
            player.host.state.value is RootState.InTitle &&
                player.host.title.value != null
        }
        return Walk(glass, titleLexicon(player.title.lexicon), hands) { player.session }
    }

    private fun episode(number: Int): EpisodePack {
        val path = "build/titles/${WalkApp.title.value}/s1/e${number.toString().padStart(DIGITS, '0')}.pack"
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
