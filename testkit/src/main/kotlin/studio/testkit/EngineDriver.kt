package studio.testkit

/** The test module supplies the typed VM calls. The harness needs neither compiler nor engine dependencies. */
public interface EngineAdapter<F, S, W, B, I> {
    public fun start(
        fixture: F,
        previous: S?,
    ): S

    public fun apply(
        fixture: F,
        world: W,
        input: I,
    ): S

    public fun world(step: S): W

    public fun block(step: S): B

    public fun check(
        fixture: F,
        world: W,
    ): List<String>

    public fun transcript(
        world: W,
        redact: Boolean,
    ): String
}

public class EngineDriver<F : Any, S : Any, W, B, I : Any> private constructor(
    private val load: (Int) -> F,
    private val adapter: EngineAdapter<F, S, W, B, I>,
    private val observe: (S, I?) -> Unit,
) {
    private val fixtures = mutableMapOf<Int, F>()
    private var current: Pair<F, S>? = null

    public val fixture: F get() = checkNotNull(current) { "Start an episode first" }.first
    public val step: S get() = checkNotNull(current) { "Start an episode first" }.second
    public val world: W get() = adapter.world(step)
    public val block: B get() = adapter.block(step)

    public fun start(episode: Int): S {
        val loaded = fixtures.getOrPut(episode) { load(episode) }
        return accept(loaded, adapter.start(loaded, current?.second), null)
    }

    public fun apply(input: I): S = accept(fixture, adapter.apply(fixture, world, input), input)

    /** Return null from the policy at a terminal block. The ceiling protects tests from a broken policy. */
    public fun runPolicy(policy: (F, S) -> I?): S {
        repeat(INPUT_LIMIT) {
            val input = policy(fixture, step) ?: return step
            apply(input)
        }
        error("Policy exceeded $INPUT_LIMIT inputs")
    }

    public fun transcript(redact: Boolean = false): String = adapter.transcript(world, redact)

    private fun accept(
        loaded: F,
        next: S,
        input: I?,
    ): S {
        val problems = adapter.check(loaded, adapter.world(next))
        check(problems.isEmpty()) { "Broken engine invariants: ${problems.joinToString()}" }
        current = loaded to next
        observe(next, input)
        return next
    }

    public companion object {
        private const val INPUT_LIMIT = 100_000

        public fun <F : Any, S : Any, W, B, I : Any> forTitle(
            id: String,
            compile: (String, Int) -> F,
            adapter: EngineAdapter<F, S, W, B, I>,
            observe: (S, I?) -> Unit = { _, _ -> },
        ): EngineDriver<F, S, W, B, I> = EngineDriver({ episode -> compile(id, episode) }, adapter, observe)
    }
}
