package studio.ui.phone.shell

import androidx.compose.runtime.Stable
import studio.engine.session.TitleSession
import studio.script.model.pack.TitlePack

/** Playback identity only. Consumers collect selectors to observe each change in the session. */
@Stable
internal class PhoneSession(
    internal val owner: TitleSession,
)

/** The verified pack does not change for the lifetime of a mounted title. */
@Stable
internal class PhoneTitle(
    internal val pack: TitlePack,
)
