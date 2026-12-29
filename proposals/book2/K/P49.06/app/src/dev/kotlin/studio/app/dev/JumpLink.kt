package studio.app.dev

// Opt in only for debug/internal. The caller checks the explicit launcher component and VIEW action.
internal object JumpLink {
    private val form = Regex("studio://title/([a-z0-9]+(?:-[a-z0-9]+)*)[?]episode=([1-9][0-9]*)&line=([1-9][0-9]*)")

    fun <T : Any> open(
        raw: String,
        explicitLauncherView: Boolean,
        installedTitle: String,
        jump: (Int, Int) -> T?,
    ): T? {
        if (!explicitLauncherView || raw.length > 128) return null
        val (title, episode, line) = form.matchEntire(raw)?.destructured ?: return null
        if (title.length > 48 || title != installedTitle) return null
        return jump(episode.toIntOrNull() ?: return null, line.toIntOrNull() ?: return null)
    }
}
