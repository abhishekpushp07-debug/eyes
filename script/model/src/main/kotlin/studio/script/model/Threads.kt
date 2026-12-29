@file:UseSerializers(ThreadIdSerializer::class, AppIdSerializer::class, ContactIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.Checked
import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId

@Serializable
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class ThreadDef private constructor(
    val id: ThreadId,
    val written: String,
    val kind: ThreadKind,
    val title: String,
    val host: AppId,
    @Serializable(with = FrozenListSerializer::class)
    val members: List<ContactId> = emptyList(),
    val preexisting: Boolean = false,
) {
    public constructor(
        id: ThreadId,
        written: String,
        kind: ThreadKind,
        title: String,
        host: AppId,
        members: Collection<ContactId> = emptyList(),
        preexisting: Boolean = false,
    ) : this(
        id,
        written,
        kind,
        title,
        host,
        members.frozenList(),
        preexisting,
    )
}

@Serializable
public data class ThreadName(
    val kind: ThreadKind,
    val title: String,
)

@Serializable
public enum class ThreadKind {
    CHAT,
    GROUP,
    SMS,
    ARCHIVE,
    UNKNOWN_NUMBER,
    APP,
    CALL,
}

public object ThreadNames {
    private const val SEPARATOR = " · "
    private val number = Regex("""^\+[0-9]""")
    private val prefix = Regex("[A-Z][A-Z0-9_]*")

    public fun classify(
        name: String,
        vocab: Vocab,
    ): Checked<ThreadName> {
        val written = name.trim().removePrefix("@ ").trim()
        if (number.containsMatchIn(written)) return Checked(ThreadName(ThreadKind.UNKNOWN_NUMBER, written))
        if (written in vocab.appNames) return Checked(ThreadName(ThreadKind.APP, written))
        val label = written.substringBefore(SEPARATOR, missingDelimiterValue = "")
        val kind = vocab.kindOf(label)
        if (kind != ThreadKind.CHAT) return Checked(ThreadName(kind, written.substringAfter(SEPARATOR)))
        val chat = ThreadName(kind, written)
        if (!prefix.matches(label)) return Checked(chat)
        val issue =
            Problem(
                ProblemCode.SEMANTIC_THREAD_PREFIX_UNKNOWN,
                Severity.WARNING,
                "Unknown thread prefix '$label', treating the full name as a chat",
            )
        return Checked(chat, listOf(issue))
    }

    private fun Vocab.kindOf(label: String): ThreadKind =
        when (label) {
            groupPrefix -> ThreadKind.GROUP
            smsPrefix -> ThreadKind.SMS
            archivePrefix -> ThreadKind.ARCHIVE
            callPrefix -> ThreadKind.CALL
            in appNames -> ThreadKind.APP
            else -> ThreadKind.CHAT
        }
}
