package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target

/** `contact(anna)`: the person herself is the answer, and none of her chats. Null for somebody who never appears. */
internal fun personTarget(call: TargetCall): Target? {
    val id = ContactId.of(call.arg).getOrNull() ?: return null
    val season = call.scope.anchors.tree.resolved
    val known =
        id in season.speakers.values ||
            season.threads.threads.values
                .any { id in it.members }
    return ContactTarget(id).takeIf { known }
}
