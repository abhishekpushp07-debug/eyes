package studio.render.scene3d.filament

/** Renderer-thread owner. The facade does not dispatch viewer events inline. */
internal class ObjectStates<Id : Any>(
    private val facade: Facade<Id>,
    private val preload: StatePreload<Id>,
    private val base: Id,
    defaults: Set<String>,
) : AutoCloseable {
    data class Moment<Id>(
        val asset: Id,
        val show: Set<String> = emptySet(),
        val hide: Set<String> = emptySet(),
        val variant: String? = null,
    )

    interface Facade<Id> {
        val applicableVariants: Set<String>

        /** Atomically replace visible pin and material without reframing. Null nodes use asset defaults. */
        fun swap(asset: Id, nodes: Set<String>?, variant: String?): Boolean
        fun dirty()
        fun stills()
    }

    class Request<Id> internal constructor(internal val target: Moment<Id>) {
        internal var ready = false
    }

    private val original = defaults.toSet()
    private var pending: Request<Id>? = null
    private var visible = Moment(base)
    private var closed = false

    fun select(moment: Moment<Id>): Request<Id>? {
        if (closed) return null
        if (moment == pending?.target) return pending
        pending = null
        if (moment.asset == base || moment == visible) {
            preload.cancelDemand()
            if (moment != visible) publish(moment.copy(show = moment.show.toSet(), hide = moment.hide.toSet()))
            return null
        }
        val request = Request(moment)
        pending = request
        route(request, preload.request(moment.asset))
        return pending
    }

    fun wipeFrame(request: Request<Id>, atRest: Boolean) {
        if (request === pending && !request.ready) {
            route(request, preload.wipeFrame(request.target.asset, atRest))
        }
    }

    private fun route(request: Request<Id>, route: StatePreload.Route) {
        when (route) {
            StatePreload.Route.STAGED -> request.ready = true
            StatePreload.Route.BEHIND_WIPE -> Unit
            StatePreload.Route.STILLS -> fallback()
        }
    }

    fun firstFrame(request: Request<Id>, success: Boolean) {
        if (request !== pending || !request.ready) return
        pending = null
        if (!success || preload.request(request.target.asset) != StatePreload.Route.STAGED) return fallback()
        publish(request.target)
    }

    private fun publish(moment: Moment<Id>) {
        val nodes = if (moment.asset == base) (original - moment.hide) + moment.show else null
        if (!facade.swap(moment.asset, nodes, moment.variant)) return fallback()
        visible = moment
        facade.dirty()
    }

    private fun fallback() {
        close()
        facade.stills()
    }

    override fun close() {
        if (closed) return
        closed = true
        pending = null
        preload.close()
    }
}
