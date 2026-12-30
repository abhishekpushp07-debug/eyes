package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import studio.engine.director.TimePolicy
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import studio.platform.Settings
import studio.platform.SettingsStore
import studio.script.model.Words
import studio.script.model.words.P64Words
import studio.ui.phone.clock.FirstCountdown
import studio.ui.phone.clock.PlayerTime
import studio.ui.phone.clock.countdownMs
import studio.ui.phone.clock.needsTime
import studio.ui.settings.SettingsRow

/** How the player wants time to run, for as long as the app is on the phone. */
@Stable
internal class PlayerClock(
    private val store: SettingsStore,
    private val scope: CoroutineScope,
) {
    val settings: StateFlow<Settings> get() = store.state

    /** Said in the settings, or [beside] the first countdown of a title. */
    fun choose(
        policy: TimePolicy,
        beside: TitleId? = null,
    ) {
        scope.launch {
            store.update { it.copy(timePolicy = policy, countdownsMet = it.countdownsMet + setOfNotNull(beside)) }
        }
    }
}

/** Without one, as in a preview, time runs as the story has it. */
internal val LocalPlayerClock: ProvidableCompositionLocal<PlayerClock?> = staticCompositionLocalOf { null }

internal fun Settings.time(
    title: TitleId,
    needsTime: Boolean,
): PlayerTime = PlayerTime(timePolicy, title in countdownsMet, needsTime)

/** The clocks of [owner] stand from the moment it opens, until this phone is on the screen and knows how they shall run. */
@Composable
internal fun PlayerClock.Running(
    owner: TitleSession,
    title: TitleId,
    phone: @Composable () -> Unit,
) {
    val saved by settings.collectAsState()
    // A full disk keeps the answer out of the settings. He is still not asked twice.
    var said by remember(owner) { mutableStateOf<TimePolicy?>(null) }
    val kept = saved.time(title, needsTime())
    val time = said?.takeIf { !kept.met }?.let { kept.copy(chosen = it, met = true) } ?: kept
    val countdown = remember(owner) { owner.state.map { it.director.countdownMs }.distinctUntilChanged() }
    val written by countdown.collectAsState(remember(owner) { owner.state.value.director.countdownMs })
    val policy = time.policy(counts = written != null)
    LaunchedEffect(owner, policy) { owner.setTimePolicy(policy) }
    FirstCountdown(
        time,
        written,
        choose = {
            said = it
            choose(it, title)
        },
        phone,
    )
}

/** What he has said about clocks, or what suits him while he has said nothing. The session hears it only at a countdown. */
@Composable
internal fun PlayerClock?.wish(): TimePolicy {
    val saved = this?.settings?.collectAsState()?.value
    return PlayerTime(saved?.timePolicy, needsTime = needsTime()).suggested
}

/** The line in the settings. A tap goes on to the next of the three. */
@Composable
internal fun PlayerClock.line(): SettingsRow {
    val policy = wish()
    // Outside a title the table of the screen holds no word of a later phase, and he would read the key itself.
    val lex = remember { Words.of(null) }
    return remember(this, policy, lex) {
        val next = TimePolicy.entries[policy.ordinal.inc() % TimePolicy.entries.size]
        SettingsRow(
            lex.text(P64Words.CLOCK_TITLE),
            lex.text(P64Words.CLOCK_ABOUT),
            lex.text(policy.word),
        ) { choose(next) }
    }
}

private val TimePolicy.word: String
    get() =
        when (this) {
            TimePolicy.Standard -> P64Words.CLOCK_AS_TOLD
            TimePolicy.Extended -> P64Words.CLOCK_THREEFOLD
            TimePolicy.Untimed -> P64Words.CLOCK_UNTIMED
        }
