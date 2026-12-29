package studio.ui.phone.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.phone.Phones
import studio.kernel.StoryInstant
import studio.ui.kit.PhoneTheme
import studio.ui.kit.Studio
import studio.ui.kit.layout.SystemBars
import studio.ui.phone.shell.LocalLockWallpaperImage
import studio.ui.phone.shell.LocalLockWallpaperMotion
import studio.ui.phone.shell.LocalPhoneSets
import studio.ui.phone.shell.LocalPhoneTitle
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.look

/** What the page of the phone in hand is drawn and heard with. */
@Stable
internal class HeldPhone(
    private val play: HandOverPlay?,
    val home: () -> ImageBitmap?,
    val cues: ShellCueOverrides,
) {
    /** The page comes up with the phone. [clock] is how its lock screen writes the hour. */
    @Composable
    fun raise(
        clock: TextStyle,
        page: @Composable () -> Unit,
    ) = if (play == null) page() else HandOver(play, clock, page)
}

/**
 * The story says whose phone it is, and all inside of [phone] is that phone: its title, colours, walls and sounds. A title
 * that is one phone brings its look along in [own] and gets its page as it is.
 */
@Composable
internal fun phoneInHand(
    installation: PhoneInstallation,
    own: PhoneSet,
    minute: State<StoryInstant?>,
    locked: () -> Boolean,
    phone: @Composable (HeldPhone) -> Unit,
) {
    val turn = turnInHand(installation, minute, locked)
    val profile = turn?.look?.profile
    if (profile == null) return phone(remember(own.home, own.cues) { HeldPhone(null, own.home, own.cues) })
    val play = remember(installation) { HandOverPlay(turn) }
    play.follow(turn, Studio.motion.reduced)
    val set = LocalPhoneSets.current?.let { it(profile) } ?: own
    val held = remember(play, set.home, set.cues) { HeldPhone(play, set.home, set.cues) }
    installation.hold(turn.look, set.cues)
    SystemBars(profile.dark)
    CompositionLocalProvider(
        LocalPhoneTitle provides turn.look.title,
        LocalLockWallpaperImage provides (set.lock ?: LocalLockWallpaperImage.current),
        LocalLockWallpaperMotion provides (set.motion ?: LocalLockWallpaperMotion.current),
    ) {
        PhoneTheme(profile) { phone(held) }
    }
}

/** Null for a title that is one phone. */
@Composable
private fun turnInHand(
    installation: PhoneInstallation,
    minute: State<StoryInstant?>,
    locked: () -> Boolean,
): PhoneTurn? {
    val session = installation.owner
    val looks =
        remember(installation) {
            installation.own.let { title ->
                Phones.all(title).associate { it.id to it.look(title) }
            }
        }
    if (looks.isEmpty()) return null
    val hands = remember(session) { session.state.map(Phones::inHand).distinctUntilChanged() }
    // The lock, the hour and the hand have a listener each, and a frame may lie between them. Whichever hears of a change
    // first, the session says whose phone it is. So the new lock screen never stands bright before the dark.
    val told by hands.collectAsState(null)
    val hand = remember(told, locked(), minute.value) { Phones.inHand(session.state.value) }
    val look = looks[hand?.phone]
    return if (hand == null || look == null) null else PhoneTurn(hand.since, look, minute.value)
}
