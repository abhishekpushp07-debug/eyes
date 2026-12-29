package studio.services.core.outbound

// P44.21 contract only. Remove this fixture when compiling against J's shared gate.
interface Outbound {
    fun <T> send(kind: OutboundKind, block: () -> T): T?
    fun count(kind: OutboundKind): Int
}
