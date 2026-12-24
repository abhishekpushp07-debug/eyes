package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import studio.engine.director.ClockSleeper
import studio.engine.director.Cue
import studio.engine.director.Gate
import studio.engine.director.Sleeper
import studio.engine.vm.Journal
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** One reader serializes all VM changes, including automatic sends from the director. */
@Suppress("LongParameterList")
public class TitleSession(
    scope: CoroutineScope,
    private val title: TitlePack,
    pack: EpisodePack,
    clock: WallClock,
    sleeper: Sleeper = ClockSleeper(clock),
    carry: Carry = Carry(),
    seed: Long = 0L,
    dispatcher: CoroutineDispatcher? = null,
    autoSend: Boolean = false,
    gate: Gate? = null,
    private val episodes: (Int) -> EpisodePack? = { n -> pack.takeIf { it.header.episode == n } },
    private val storage: SessionStorage? = null,
) {
    private val actor =
        SessionActor(scope, title, pack, clock, sleeper, carry, seed, dispatcher, autoSend, gate, episodes, storage)

    @get:JvmSynthetic internal val world: World get() = actor.world

    @get:JvmSynthetic internal val journal: Journal get() = actor.journal

    public val state: StateFlow<SessionState> get() = actor.state
    public val cues: Flow<Cue> get() = actor.cues

    public fun intent(intent: Intent) {
        actor.intent(intent)
    }

    public suspend fun flush(): Boolean = actor.flush()

    public fun debugHash(): String? = if (storage?.debug == true) WorldHash.of(state.value.view.raw) else null
}
