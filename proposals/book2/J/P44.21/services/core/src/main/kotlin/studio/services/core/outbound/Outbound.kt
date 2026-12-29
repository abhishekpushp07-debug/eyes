package studio.services.core.outbound

import studio.services.core.identity.Identity
import studio.services.core.identity.IdentityState

public enum class OutboundKind { CloudSave, AchievementUnlock }

public interface Outbound {
    public fun <T> send(kind: OutboundKind, block: () -> T): T?
    public fun count(kind: OutboundKind): Int
}

/** One serialized writer per immutable client and title. Authorize at immediate dispatch only. */
public class OutboundGate(
    private val identity: Identity,
    private val session: () -> Any,
    private val cloudAllowed: () -> Boolean,
    private val onTitlePage: () -> Boolean,
) : Outbound {
    private val original = session()
    private val player = (identity.state.value as? IdentityState.SignedIn)?.player
    private val calls = IntArray(OutboundKind.entries.size)
    private var busy = false

    private fun current(): Boolean = player != null && session() === original &&
        (identity.state.value as? IdentityState.SignedIn)?.player === player

    override fun count(kind: OutboundKind): Int = calls[kind.ordinal]

    override fun <T> send(kind: OutboundKind, block: () -> T): T? {
        if (busy || count(kind) == Int.MAX_VALUE) return null
        busy = true
        try {
            if (!current()) return null
            val allowed = when (kind) {
                OutboundKind.CloudSave -> cloudAllowed()
                OutboundKind.AchievementUnlock -> onTitlePage()
            }
            if (!allowed || !current()) return null
            calls[kind.ordinal]++
            return block()
        } finally {
            busy = false
        }
    }
}
