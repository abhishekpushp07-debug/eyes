package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What a phone kept a register of, written as `kind = "battery"` in its `[[log]]`. A register without a kind, or with one
 * that this version does not know, is the plain table of rows.
 *
 * A row says when, and what: the level or the count stands alone in a cell or in the text ("81 %", "1,240 steps"). A cell with
 * a clock ("10:40") says until when. A row without it says nothing about its end.
 */
public enum class RecordKind(
    public val wire: String,
    public val form: Form,
) {
    BATTERY("battery", Form.LINE),
    STEPS("steps", Form.BARS),
    SCREEN("screen", Form.BLOCKS),
    NOTICES("notices", Form.BLOCKS),
    NETWORKS("networks", Form.BLOCKS),
    CARS("cars", Form.BLOCKS),
    ;

    /** How a phone draws it. */
    public enum class Form { LINE, BARS, BLOCKS }

    public companion object {
        public fun of(register: JsonObject?): RecordKind? {
            val word = (register?.get("kind") as? JsonPrimitive)?.takeIf { it.isString }?.content
            return entries.firstOrNull { it.wire == word }
        }
    }
}
