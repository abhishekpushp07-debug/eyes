package studio.script.compiler.ast

import studio.kernel.PinId
import studio.kernel.SourceRef

sealed class Item(val ref: SourceRef) {
    class Pin(val id: PinId, val description: String, ref: SourceRef) : Item(ref)
    class Message(val text: String, val time: String, ref: SourceRef) : Item(ref)
    class Event(val text: String, ref: SourceRef) : Item(ref)
    class Choice(val prompt: String, ref: SourceRef) : Item(ref)
}
