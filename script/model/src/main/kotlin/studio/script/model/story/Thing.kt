package studio.script.model.story

import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target

/**
 * The thing that a player opens to reach this. Null: the way there is free, like an app or a list.
 * A line, a row or a detail belongs to its page, so nobody pays twice for one paper.
 */
public fun Target.thing(): Target? =
    when (this) {
        is Target.Thread, is Target.File -> this
        is Target.Message -> Target.Thread(thread)
        is Target.Line -> Target.File(file)
        is Target.Hotspot -> Target.File(asset)
        is LogRowTarget -> Target.File(file)
        is DetailTarget -> Target.File(asset)
        is Phrase -> if (of is Target.Text) this else of.thing()
        else -> (this as? Details)?.of?.thing()
    }
