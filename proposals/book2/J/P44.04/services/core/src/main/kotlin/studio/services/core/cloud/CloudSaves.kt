package studio.services.core.cloud

import java.util.UUID
import studio.kernel.TitleId

public data class CloudMeta(
    val episode: Int,
    val fraction: Float,
    val playSeconds: Long,
    val writtenAtEpochMs: Long,
    val installLabel: String,
    val bytes: Int,
)

public sealed interface CloudResult<out T> {
    public data class Success<T>(val value: T) : CloudResult<T>

    public enum class Failure : CloudResult<Nothing> {
        Offline, NotSignedIn, ConsentRequired, Quota, Conflict, Missing,
    }
}

public interface CloudSaves {
    public suspend fun peek(title: TitleId): CloudResult<CloudMeta?>

    public suspend fun download(title: TitleId): CloudResult<ByteArray>

    public suspend fun upload(title: TitleId, bytes: ByteArray, meta: CloudMeta): CloudResult<Unit>

    public suspend fun delete(title: TitleId): CloudResult<Unit>
}

/** Retain this result with the displayed summary until the player acts. */
public interface CloudOffers : CloudSaves {
    public suspend fun offer(title: TitleId): CloudResult<CloudOffer>

    /** Ask once at the actual metadata read, after any preparation. No unguarded fallback. */
    public suspend fun offer(title: TitleId, admit: () -> Boolean): CloudResult<CloudOffer> =
        CloudResult.Failure.Conflict
}

/** Invoke once around the immediate adapter submission. Await any returned receipt outside this call. */
public interface UploadDispatch {
    public fun <T : Any> submit(send: () -> T): T?
}

/** Evidence for an absent summary, scoped to the same conditional offer. */
public enum class Absence { NeverWritten, Deleted, Unknown }

/** A metadata-only observation. Each action targets exactly this profile, title and remote revision. */
public interface CloudOffer {
    public val title: TitleId
    public val meta: CloudMeta?
    public val absence: Absence get() = Absence.Unknown

    /** Exact tombstone observed, or reserved for this occupied offer's deletion. Null without proof. */
    public val deletionId: UUID? get() = null

    /** No I/O. False when continuity cannot be established. True grants no permission to write. */
    public fun isCurrent(): Boolean

    public suspend fun download(): CloudResult<ByteArray>

    /** Require separate admission for the exact accepted observation, immediately before reading bytes. */
    public suspend fun download(admit: () -> Boolean): CloudResult<ByteArray> = CloudResult.Failure.Conflict

    public suspend fun upload(bytes: ByteArray, meta: CloudMeta): CloudResult<Unit>

    /** A provider without a synchronous submission boundary must refuse the guarded operation. */
    public suspend fun upload(bytes: ByteArray, meta: CloudMeta, dispatch: UploadDispatch): CloudResult<Unit> =
        CloudResult.Failure.Conflict

    public suspend fun delete(): CloudResult<Unit>

    /** Check the exact offer and setting revision, then require admission immediately before removal. */
    public suspend fun delete(admit: () -> Boolean): CloudResult<Unit> = CloudResult.Failure.Conflict
}

/** The app requests this local action only after episode one. An answer never starts a transfer. */
public fun interface ConsentPrompts {
    /** Null unless this title is unanswered on the current signed-in profile and install. */
    public fun firstAnswer(title: TitleId): ((Boolean) -> Boolean)?
}
