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
    /** The size of the letters in the settings of the phone. */
    val letters: Float? = if (large) LARGE else null,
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
        if (letters != null) config.fontScale = letters
        if (night) {
            config.uiMode =
                (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        player.owner.configurationChange(config).visible()
        player.settle()
    }

    private companion object {
        const val LARGE = 1.5f
    }
}
