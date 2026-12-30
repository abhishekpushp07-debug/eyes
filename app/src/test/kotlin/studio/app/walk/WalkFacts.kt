package studio.app.walk

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.sim.walk.PlayingTime
import studio.sim.walk.WalkPlan
import studio.testkit.VirtualDirector
import java.io.File
import kotlin.coroutines.ContinuationInterceptor

/** What a walk can say about itself in numbers, kinds and names of files, without a word of the story. [WalkPage] shows it. */
internal class WalkFacts(
    val walk: String,
    plans: List<WalkPlan>,
    private val state: () -> SessionState,
) : AtStop {
    val evenings = plans.map(::Evening)

    /** What [StopFinding] has to say. Each line begins with its stop. */
    var found = emptyList<String>()

    /** Where the pictures of this walk lie. */
    val folder: String = folder(walk)

    /** Null: every evening came to its end. */
    val stopped: Evening? get() = evenings.firstOrNull { !it.ended }

    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        val way = plan.beats[answer].input.way { state().interaction ?: throw Lost("Nothing is asked") }
        evening(plan).stops += way
    }

    override fun end(plan: WalkPlan) {
        evening(plan).ended = true
    }

    private fun evening(plan: WalkPlan) = evenings.single { it.plan === plan }

    internal class Evening(
        val plan: WalkPlan,
    ) {
        val number: Int = plan.pack.header.episode
        val answers: Int = plan.beats.size

        /** The questions to which the walk has come, each by the way to answer it. */
        val stops = mutableListOf<String>()
        var ended = false

        /** Whatever the story names and nobody has made yet: its kind and its name. */
        val empty: List<Pair<String, String>> =
            plan.pack.header.assetRefs
                .filter { it.placeholder }
                .map { it.kind to it.id }

        fun name(stop: Int) = "e$number-${stop.inc()}"

        fun picture(
            folder: File,
            stop: Int,
        ) = File(folder, "${name(stop)}-${stops[stop]}.png")

        /** Played once more without a screen, and only once. Null: that did not come to its end either. */
        val time: PlayingTime? by lazy {
            runCatching {
                VirtualDirector<TitleSession, SessionState>(
                    { scope, clock ->
                        val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                        TitleSession(scope, plan.title, plan.pack, clock, carry = plan.before, dispatcher = dispatcher)
                    },
                    { it.state },
                ).use { PlayingTime.of(plan, it.director, it::advance) }
            }.getOrNull()
        }
    }

    companion object {
        /** Two roads have the same stops, so each has a folder of its own. */
        fun folder(walk: String): String = walk.replace(Regex("[^\\p{L}\\p{N}=]+"), "-").trim('-')
    }
}
