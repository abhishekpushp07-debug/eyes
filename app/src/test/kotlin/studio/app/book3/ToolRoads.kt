package studio.app.book3

import studio.app.Disturbance
import studio.app.SlicePlayer
import studio.app.disturb

/**
 * Every road on which the phone takes a tool off the screen, each to its end and as far back as the story: only the table still
 * has to be opened again. A test of a tool lays something out, walks all of them and looks whether it lies there unchanged.
 */
internal val toolRoads: Map<String, (SlicePlayer) -> Unit> =
    mapOf(
        "Back, to look something up" to { it.back() },
        "The settings" to {
            it.host.openPlayerSettings()
            it.settle(FEW_FRAMES)
            it.host.settingsVisible.value = false
            it.settle(FEW_FRAMES)
        },
        "The library" to {
            it.leave()
            it.openParcel()
        },
        "The phone is turned" to { it.disturb(Disturbance.ROTATE) {} },
        "An hour away" to { it.disturb(Disturbance.BACKGROUND_HOUR) {} },
        "The app is ended with the table open" to { it.disturb(Disturbance.RECREATE) {} },
    )
