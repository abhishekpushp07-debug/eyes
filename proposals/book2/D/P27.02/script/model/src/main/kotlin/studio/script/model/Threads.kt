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
    RECORDING,
}

public object ThreadNames {
    private const val SEPARATOR = " · "
    private val number = Regex("""^\+[0-9]""")
    private val prefix = Regex("[A-Z][A-Z0-9_]*")

    public fun classify(
        name: String,
        vocab: Vocab,
    ): Checked<ThreadName> = classify(name, vocab, null, SEPARATOR)

    public fun classify(
        name: String,
        manifest: TitleManifest,
        separator: String = SEPARATOR,
    ): Checked<ThreadName> = classify(name, manifest.vocab, manifest.apps, separator)

    private fun classify(
        name: String,
        vocab: Vocab,
        apps: List<AppDef>?,
        separator: String,
    ): Checked<ThreadName> {
        val written = name.trim().removePrefix("@ ").trim()
        if (separator.isBlank()) return unknownChat(written, "Invalid thread separator")
        if (number.containsMatchIn(written)) return Checked(ThreadName(ThreadKind.UNKNOWN_NUMBER, written))
        if (apps?.any { it.label == written } ?: (written in vocab.appNames)) {
            return Checked(ThreadName(ThreadKind.APP, written))
        }
        val label = written.substringBefore(separator, missingDelimiterValue = "")
        val place = written.substringAfter(separator)
        val app = apps?.singleOrNull { it.label == label }
        if (app?.kind == "recorder" && place.isNotBlank()) {
            return Checked(ThreadName(ThreadKind.RECORDING, place))
        }
        val kind =
            when (label) {
                vocab.groupPrefix -> ThreadKind.GROUP
                vocab.smsPrefix -> ThreadKind.SMS
                vocab.archivePrefix -> ThreadKind.ARCHIVE
                else ->
                    if (app != null || (apps == null && label in vocab.appNames)) ThreadKind.APP else ThreadKind.CHAT
            }
        if (kind != ThreadKind.CHAT) return Checked(ThreadName(kind, place))
        val chat = ThreadName(kind, written)
        if (label.isBlank() || (apps == null && !prefix.matches(label))) return Checked(chat)
        return unknownChat(written, "Unknown thread prefix '$label'")
    }

    private fun unknownChat(written: String, reason: String): Checked<ThreadName> {
        val issue =
            Problem(
                ProblemCode.SEMANTIC_THREAD_PREFIX_UNKNOWN,
                Severity.WARNING,
                "$reason, treating the full name as a chat",
            )
        return Checked(ThreadName(ThreadKind.CHAT, written), listOf(issue))
    }
}
