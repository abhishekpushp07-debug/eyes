package studio.ui.phone.plugin

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Selectors
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.ui.phone.shell.PhoneNavigator

/** Only title-owned resources opt into disposal. App-wide caches live longer than a playback. */
public interface PlaybackServices : AutoCloseable

/** Bind once after the session starts. The plugin gets the selector facade, never the session writer. */
@Stable
public class SessionPhoneHost<R, Request, out Services>(
    private val owner: TitleSession,
    title: TitlePack,
    navigator: PhoneNavigator<R, Request>,
    override val services: Services,
    private val emit: (String) -> Unit,
) : PhoneHost<Selectors, TitlePack, Intent, R, Request, Services>,
    AutoCloseable {
    private val playback = owner.state.value.playback
    private var attached by mutableStateOf(true)
    private var shown: () -> TitlePack = { title }
    override val title: TitlePack get() = shown()
    override val session: Selectors = owner.selectors
    override val lex: Lexicon = Lexicon.layered(Words.of(title.manifest.locale), Lexicon(title.lexicon))
    override val nav: PhoneNavigator<R, Request> = AttachedNavigator(navigator, ::active)

    /** Match a graph-owned controller without handing the mutable actor to a plugin. */
    public fun attachedTo(session: TitleSession): Boolean = owner === session && active()

    /** On several phones the title looks as on the one in the hand. */
    internal fun follow(title: () -> TitlePack) {
        shown = title
    }

    private fun active(): Boolean {
        val current = owner.state.value
        return attached && current.playback == playback && current.status == SessionStatus.PLAYING
    }

    override fun intent(intent: Intent) {
        if (active()) owner.intent(intent)
    }

    override fun cue(id: String) {
        if (active()) emit(id)
    }

    override fun close() {
        if (!attached) return
        attached = false
        (services as? PlaybackServices)?.close()
    }
}

private class AttachedNavigator<R, Request>(
    private val delegate: PhoneNavigator<R, Request>,
    private val active: () -> Boolean,
) : PhoneNavigator<R, Request> {
    override fun open(
        app: AppId,
        route: R,
    ) {
        if (active()) delegate.open(app, route)
    }

    override fun push(route: R) {
        if (active()) delegate.push(route)
    }

    override fun back() {
        if (active()) delegate.back()
    }

    override fun home() {
        if (active()) delegate.home()
    }

    override fun showSurface(request: Request) {
        if (active()) delegate.showSurface(request)
    }
}
