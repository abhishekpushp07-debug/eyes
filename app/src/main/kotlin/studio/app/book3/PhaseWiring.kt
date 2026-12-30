package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import studio.app.RootHost
import studio.script.model.pack.TitlePack
import studio.surfaces.coach.Gesture
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.SurfacePlugin

/**
 * What one phase of Book 3 adds to the phone. A phase fills its own file and edits neither this one nor PluginWiring.
 * Badges and routes come with the [AppPlugin]. A kind that is registered twice stops the start and is named.
 */
@Stable
internal interface PhaseWiring {
    /** Apps while a title plays. The launcher shows only the kinds that the title declares. */
    fun apps(at: PlayingTitle): List<AppPlugin> = emptyList()

    /** Tools while a title plays. One that is a ScenePlugin too also draws the scene while its room is open. */
    fun tools(at: PlayingTitle): List<SurfacePlugin> = emptyList()

    /** What the gesture coach shows once in a tool of this phase, by its kind. A tool without a row has no coach. */
    val gestures: Map<String, Gesture> get() = emptyMap()

    /**
     * The kinds of [apps] without a session. A title is held against this list before it opens. The app asks only once,
     * for all its titles, and [title] is then null: answer null with every kind.
     */
    fun catalog(title: TitlePack?): List<AppPlugin> = emptyList()

    /**
     * Around the playing phone: a recorder, a call over every app. Draw [content] once. The settings take the phone
     * away and bring it back with a new [at] while the session goes on. So an end here is a pause and not the end of
     * the playback: remember by the owner and the playback, never by [at], and catch up when the phone comes back.
     */
    @Composable
    fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) = content()

    /**
     * Around the library and the settings, with a shelf and without: a door, a question, a page of its own. Bring your
     * own StudioTheme. A line in the settings goes through LocalSettingsRows. With a shelf this stays composed behind
     * the playing phone, covered and unheard, so look at [RootHost.state] first.
     */
    @Composable
    fun Outside(
        host: RootHost,
        content: @Composable () -> Unit,
    ) = content()
}

/** Every open phase, in the order in which its apps and tools are registered. */
internal val phaseWirings: List<PhaseWiring> =
    listOf(
        P51Wiring,
        P52Wiring,
        P53Wiring,
        P54Wiring,
        P57Wiring,
        P58Wiring,
        P59Wiring,
        P61Wiring,
        P62Wiring,
        P63Wiring,
        P64Wiring,
        P65Wiring,
        P67Wiring,
        P68Wiring,
        P70Wiring,
        P71Wiring,
        P72Wiring,
        P73Wiring,
    )

@Composable
internal fun AroundPhone(
    at: PlayingTitle,
    content: @Composable () -> Unit,
) {
    val phone = remember(at, content) { nested(content) { phase, inner -> phase.Around(at, inner) } }
    // Outside of every phase, so that a page around the phone and the call inside it know of each other.
    CompositionLocalProvider(LocalGlass provides remember(at.owner) { Glass(at.owner) }, phone)
}

@Composable
internal fun OutsidePhone(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val library = remember(host, content) { nested(content) { phase, inner -> phase.Outside(host, inner) } }
    library()
}

/** The first phase stands outermost. */
internal fun nested(
    content: @Composable () -> Unit,
    phases: List<PhaseWiring> = phaseWirings,
    around: @Composable (PhaseWiring, @Composable () -> Unit) -> Unit,
): @Composable () -> Unit =
    phases.foldRight<PhaseWiring, @Composable () -> Unit>(content) { phase, inner -> { around(phase, inner) } }
