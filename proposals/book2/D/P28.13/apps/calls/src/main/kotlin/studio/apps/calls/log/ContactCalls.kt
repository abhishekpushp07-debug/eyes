package studio.apps.calls.log

import studio.engine.session.ContactId

/** Navigation requests only. The receiving host must separately authorize any performed call. */
internal class ContactCalls(
    val contact: ContactId,
    val calls: List<CallLogScreen.Call>,
    private val consume: () -> Boolean,
) {
    fun openConversation(navigate: (ContactId) -> Unit) {
        if (consume()) navigate(contact)
    }

    fun call(request: (ContactId) -> Unit) {
        if (consume()) request(contact)
    }
}
