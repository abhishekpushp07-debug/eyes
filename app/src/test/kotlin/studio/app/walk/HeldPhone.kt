package studio.app.walk

import android.content.res.Configuration
import kotlinx.coroutines.async
import studio.app.SlicePlayer
import studio.platform.Settings

/** One way to hold the phone and to live with it. The story must not know about any of it. */
@Suppress("LongParameterList") // Each is one thing that a person can set.
internal class HeldPhone(
    val name: String,
    /** The language of the words around the story. Null: as the title has them. */
    val language: String? = null,
    val large: Boolean = false,
    /** How large the letters are, as a part of their usual size. */
    val letters: Float = if (large) LARGE else USUAL,
    val night: Boolean = false,
    val spoken: Boolean = false,
    val settings: (Settings) -> Settings = { it },
) {
    override fun toString() = name

    fun prepare(player: SlicePlayer) {
        val graph = player.host.graph
        val saved = player.host.scope.async { graph.settings.update(settings) }
        player.advanceUntil("the settings") { saved.isCompleted }
        val config = Configuration(player.activity.resources.configuration)
        config.fontScale = letters
        if (night) {
            config.uiMode =
                (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        player.owner.configurationChange(config).visible()
        player.settle()
    }

    companion object {
        private const val USUAL = 1f
        private const val LARGE = 1.5f
        const val TWICE = 2f
    }
}
