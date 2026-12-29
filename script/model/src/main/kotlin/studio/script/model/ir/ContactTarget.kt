package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.ContactId
import studio.script.model.ContactIdSerializer

/** A person, by the contact and never by a name that one phone gave him. */
@Serializable
@SerialName("contact")
public data class ContactTarget(
    @Serializable(with = ContactIdSerializer::class)
    val id: ContactId,
) : Target
