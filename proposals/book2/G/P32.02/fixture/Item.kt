package studio.engine.world

import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body

sealed interface Item {
    data class Bubble(val seq: Int, val at: StoryInstant?, val body: Body, val dated: Boolean = false) : Item
    data class PinDrop(val seq: Int, val at: StoryInstant?, val pin: PinId) : Item
}
