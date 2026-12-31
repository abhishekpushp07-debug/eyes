package studio.ui.phone.scene

import studio.ui.phone.scene.SpokenLine.Part
import studio.ui.phone.scene.SpokenLine.Role
import studio.ui.phone.scene.SpokenLine.Surface

/** Retain on the UI thread for one playback. Capture the frame at gesture start. */
internal class AwayScene {
    enum class Node { STATUS_BAR, CLOCK, BANNER, RECORDING_DOT, HANDLE }
    enum class Action { SHADE, SEARCH, EVIDENCE, TOOLS, PHONE }
    enum class Haptic(val key: String) { SET_DOWN("set-down"), PICK_UP("pick-up") }

    class Frame internal constructor(val phoneVisible: Boolean) {
        fun nodes(available: Set<Node>) = if (phoneVisible) available else emptySet()
    }

    class Beat private constructor(val parts: List<Part>, val surface: Surface = Surface.SCENE) {
        companion object {
            fun narration(text: String) = Beat(listOf(Part(Role.SERIF_ITALIC, text)))
            fun speech(line: SpokenLine) = Beat(line.parts, line.surface)
        }
    }

    class Memory internal constructor(val smallTopMark: String?, val beats: List<Beat>) {
        val widerSpacing = true

        fun draw(layer: PlaceSceneLayer, canvas: PlaceCanvas) {
            layer.draw(canvas, availableDepth = null, allowDepth = false)
            canvas.wash(0x33000000) // One proposed grade step, over the backdrop only.
        }
    }

    class Exit internal constructor(val departure: Long, val searchNarration: List<String>) {
        val haptic = Haptic.PICK_UP
    }

    var frame = Frame(true)
        private set
    var memory: Memory? = null
        private set
    private var latest: Long? = null
    private var visit: SceneTransitions? = null
    private var pending: Exit? = null

    fun dispatch(origin: Frame, action: Action, open: (Action) -> Unit): Boolean {
        if (origin !== frame || !frame.phoneVisible) return false
        open(action)
        return true
    }

    fun enter(departure: Long, transitions: SceneTransitions, lexiconMark: String): Haptic? {
        if (!frame.phoneVisible || latest?.let { departure <= it } == true) return null
        transitions.stage(false, null, null)
        if (!transitions.showPlace) return null // A retired visit cannot stage the departure.
        latest = departure
        visit = transitions
        frame = Frame(false)
        memory = Memory(lexiconMark.takeIf { it.isNotBlank() }, emptyList())
        return Haptic.SET_DOWN
    }

    /** Position is the zero-based offset within the director's already revealed away beats. */
    fun reveal(departure: Long, position: Int, beat: Beat): Boolean {
        val current = memory ?: return false
        if (departure != latest || position != current.beats.size || beat.surface != Surface.SCENE) return false
        memory = Memory(current.smallTopMark, buildList {
            addAll(current.beats)
            add(beat)
        })
        return true
    }

    /** Complete only after the writer has committed the return. A stack still owns input until resume. */
    fun leave(departure: Long, joinedInHand: Boolean): Exit? {
        val current = memory ?: return null
        if (departure != latest) return null
        val exit = Exit(departure, buildList {
            for (beat in current.beats) add(buildString {
                for (part in beat.parts) {
                    if (part.role == Role.SPEAKER_LABEL || part.text.isEmpty()) continue
                    if (isNotEmpty() && !last().isWhitespace() && !part.text.first().isWhitespace()) append(' ')
                    append(part.text)
                }
            })
        })
        if (!joinedInHand) {
            visit?.leave()
            visit = null
        }
        memory = null
        pending = exit
        return exit
    }

    fun resume(exit: Exit): Boolean {
        if (pending !== exit) return false
        pending = null
        visit?.stage(true, null, null)
        visit = null
        frame = Frame(true)
        return true
    }
}
