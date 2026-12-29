package studio.engine.world

import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body

typealias Ctx = studio.script.model.ir.OpContext
sealed class Item(val seq: Int, val at: StoryInstant? = null) {
    class Bubble(seq: Int, val body: Body, time: StoryInstant? = null) : Item(seq, time) {
        val from = ContactId("sender")
    }
    class Pill(seq: Int) : Item(seq)
    class PinDrop(seq: Int, val pin: PinId) : Item(seq)
    class Narration(seq: Int, val beats: List<String>) : Item(seq)
}

class PinState(val grantedSeq: Int)
class Inventory(val pins: Map<PinId, PinState>)
class World(val inventory: Inventory = Inventory(emptyMap()))
