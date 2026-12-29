package studio.services.core

import studio.services.core.delivery.PackDelivery
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event

/** Core test fixture. Keep transport identity inside core, including for a queued callback. */
class NetworkTransfer private constructor(private val fake: FakeDelivery) : PackDelivery by fake {
    constructor(sizes: Map<UnitId, Long>) : this(FakeDelivery(sizes))

    fun progress(done: Long): () -> Boolean {
        val original = checkNotNull(fake.active)
        return { fake.advance(original, Event.Progress(done)) }
    }

    fun drain() {
        val original = checkNotNull(fake.active)
        check(fake.advance(original, Event.Stopped))
        check(!fake.advance(original, Event.Discard(null)))
        check(fake.advance(original, Event.Discard(original)))
        check(fake.active == null)
    }

    fun installed() = fake.advance(checkNotNull(fake.active), Event.Verified)
}
