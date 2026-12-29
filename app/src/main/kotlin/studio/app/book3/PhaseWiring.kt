package studio.app.book3

import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.SurfacePlugin

/**
 * What one phase of Book 3 adds to the phone. A phase fills its own file and edits neither this one nor PluginWiring.
 * Badges and routes come with the [AppPlugin]. A kind that is registered twice stops the start and is named.
 */
internal interface PhaseWiring {
    /** Apps while a title plays. The launcher shows only the kinds that the title declares. */
    fun apps(at: PlayingTitle): List<AppPlugin> = emptyList()

    /** Tools while a title plays. PluginWiring adds the gesture coach. */
    fun tools(at: PlayingTitle): List<SurfacePlugin> = emptyList()

    /** The kinds of [apps] without a session. A title is held against this list before it opens. */
    fun catalog(title: TitlePack?): List<AppPlugin> = emptyList()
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
