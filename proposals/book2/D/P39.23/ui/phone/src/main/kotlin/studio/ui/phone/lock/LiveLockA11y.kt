package studio.ui.phone.lock

/** No focus requests or scheduled actions. Keep the clock node stable while the choices appear. */
object LiveLockA11y {
    class Lock(val description: String, val unlockLabel: String, val unlock: () -> Boolean)
    class Button(val label: String, val click: () -> AnchorOffer.Outcome)
    class Offer(val clock: String, val announcement: String?, val actions: List<Button>, val close: Button)

    fun between(phone: BetweenEpisodes, current: () -> BetweenEpisodes.Visit?, unlock: String): Lock? {
        val visit = current() ?: return null
        val lock = phone.observe() as? BetweenEpisodes.Screen.Lock ?: return null
        if (current() !== visit) return null
        val text = listOfNotNull(lock.dimmedLastLine, lock.arrival).joinToString("\n")
        return Lock(text, unlock) { phone.act(visit, BetweenEpisodes.ViewIntent.Unlock) }
    }

    fun offer(source: AnchorOffer, lock: AnchorOffer.Lock, close: String): Offer {
        val dismiss = Button(close) { source.close(lock) }
        val choices = lock.choices ?: return Offer(lock.storyClock, null, emptyList(), dismiss)
        val text = listOfNotNull(choices.until, choices.explanation, choices.tonight, choices.now).joinToString("\n")
        val actions = listOf(
            Button(choices.tonight) { source.choose(lock, AnchorOffer.Action.Tonight) },
            Button(choices.now) { source.choose(lock, AnchorOffer.Action.Now) },
        )
        return Offer(lock.storyClock, text, actions, dismiss)
    }
}
