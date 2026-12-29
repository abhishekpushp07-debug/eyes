package studio.engine.world

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body

typealias Ctx = studio.script.model.ir.OpContext
sealed class Item(val seq: Int, val at: StoryInstant? = null) {
    class Bubble(seq: Int, val body: Body, time: StoryInstant? = null) : Item(seq, time) {
        val from = ContactId("sender")
    }
    class Pill(seq: Int) : Item(seq)
    class PinDrop(seq: Int) : Item(seq)
    class Narration(seq: Int, val beats: List<String>) : Item(seq)
}
