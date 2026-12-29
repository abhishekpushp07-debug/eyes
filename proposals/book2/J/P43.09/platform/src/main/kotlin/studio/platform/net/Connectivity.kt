package studio.platform.net

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Link { None, Metered, Unmetered }

interface Connectivity {
    val link: StateFlow<Link>
}

/** One instance per default-network registration. Deliver callbacks and close in order on one writer. */
class CallbackConnectivity : Connectivity {
    class Connection internal constructor()

    private val current = MutableStateFlow(Link.None)
    override val link = current.asStateFlow()
    private var active: Connection? = null
    private var closed = false

    /** Associate this token with the observed network, including when its name or handle is reused. */
    fun available(): Connection = Connection().also {
        if (!closed) {
            active = it
            current.value = Link.None
        }
    }

    fun capabilities(connection: Connection, validated: Boolean, metered: Boolean?) {
        if (connection !== active) return
        current.value = when {
            !validated || metered == null -> Link.None
            metered -> Link.Metered
            else -> Link.Unmetered
        }
    }

    fun lost(connection: Connection) {
        if (connection !== active) return
        active = null
        current.value = Link.None
    }

    fun close() {
        closed = true
        active = null
        current.value = Link.None
    }
}

class FakeConnectivity(initial: Link = Link.None) : Connectivity {
    private val current = MutableStateFlow(initial)
    override val link = current.asStateFlow()

    fun set(link: Link) {
        current.value = link
    }
}
