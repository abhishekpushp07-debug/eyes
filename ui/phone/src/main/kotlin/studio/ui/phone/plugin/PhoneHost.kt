package studio.ui.phone.plugin

import androidx.compose.runtime.Stable
import studio.kernel.Lexicon
import studio.ui.phone.shell.PhoneNavigator

/**
 * Stable per-title capability boundary. S is the selector facade, T the title pack,
 * I the intent type, and Services the installation's registry / device / media slots.
 * Changing values belong in observable selectors, never mutable host properties.
 */
@Stable
public interface PhoneHost<out S, out T, in I, in R, in Request, out Services> {
    public val session: S
    public val nav: PhoneNavigator<R, Request>
    public val title: T
    public val lex: Lexicon
    public val services: Services

    public fun intent(intent: I)

    public fun cue(id: String)
}
