package studio.engine.director

import studio.engine.vm.OutcomeDelivery
import studio.script.model.ir.OutcomePoint

/** Fresh step only. All three callbacks enqueue actions. Drain only while canReveal is true. */
internal fun <E> StageSleep<OutcomePoint>.schedule(
    emits: List<E>,
    deliveries: List<OutcomeDelivery>,
    event: (E) -> Unit,
    barrier: (() -> StageSleep.Opening) -> Unit,
    input: () -> Unit,
) {
    var previous = 0
    for ((count, _) in deliveries) {
        require(count > previous && count <= emits.size)
        previous = count
    }
    var index = 0
    for ((count, point) in deliveries) {
        while (index < count) event(emits[index++])
        if (scheduled(point)) barrier { checkNotNull(afterItem(point)) }
    }
    while (index < emits.size) event(emits[index++])
    input()
}
