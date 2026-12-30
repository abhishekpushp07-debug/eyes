package studio.script.compiler.ast

import studio.kernel.PinId
import studio.kernel.SourceRef

sealed interface Item {
    val ref: SourceRef
    data class Message(override val ref: SourceRef, val time: String?, val text: String) : Item
    data class Event(override val ref: SourceRef, val text: String) : Item
    data class Pin(override val ref: SourceRef, val id: PinId) : Item
    data class Choice(override val ref: SourceRef, val prompt: String) : Item
}
