package studio.services.core

import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.DeliveryOwner.Client
import studio.services.core.delivery.DeliveryOwner.Operation
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event

/** Compile only with the service test fixture. The app cannot construct attempts or read the journal. */
class TransferProbe(private val unit: UnitId, bytes: Long) {
    private val transport = FakeDelivery(mapOf(unit to bytes))
    private val journal = DeliveryOwner.Journal("site", transport) { 1L }

    fun newOwner() = DeliveryOwner(journal)
    val state: DeliveryState get() = transport.state(unit).value
    val idle get() = transport.active == null
    val draining get() = transport.draining
    val mobile get() = checkNotNull(transport.active).allowMetered

    fun progress(owner: DeliveryOwner, client: Client, operation: Operation, bytes: Long) =
        owner.advance(client, operation, Event.Progress(bytes))

    fun verify(owner: DeliveryOwner, client: Client, operation: Operation) =
        owner.advance(client, operation, Event.Verified)

    fun queuedProgress(bytes: Long): () -> Boolean {
        val attempt = checkNotNull(transport.active)
        return { transport.advance(attempt, Event.Progress(bytes)) }
    }
}
