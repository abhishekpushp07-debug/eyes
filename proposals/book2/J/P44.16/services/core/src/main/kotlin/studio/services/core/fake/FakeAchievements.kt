package studio.services.core.fake

import studio.services.core.games.Achievements

public class FakeAchievements : Achievements {
    private val submitted = mutableListOf<String>()
    public val attempts: List<String> get() = submitted.toList()
    public var confirm: Boolean = true
    public var beforeSubmit: suspend () -> Unit = {}

    override suspend fun unlock(platformId: String, allowed: () -> Boolean): Boolean {
        beforeSubmit()
        if (!allowed()) return false
        submitted.add(platformId)
        return confirm
    }
}
