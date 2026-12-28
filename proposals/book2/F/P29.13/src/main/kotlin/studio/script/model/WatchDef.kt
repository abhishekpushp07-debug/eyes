package studio.script.model

/** Only the condition goes to the evaluator. The phone receives appearance and a Boolean result. */
data class WatchDef<AppId, out Expression>(
    val condition: WatchCondition<Expression>,
    val appearance: WatchAppearance<AppId>,
)

sealed interface WatchCondition<out Expression> {
    data object Always : WatchCondition<Nothing>
    data class When<Expression>(val expression: Expression) : WatchCondition<Expression>
}

class WatchAppearance<AppId>(
    val spaceBarLabel: String,
    val indicatorId: String,
    clean: Collection<AppId> = emptySet(),
) {
    private val exempt = clean.toSet()

    init {
        require(spaceBarLabel.isNotBlank() && spaceBarLabel.none(Char::isISOControl))
        require(indicatorId.isNotBlank() && indicatorId.none(Char::isISOControl))
    }

    fun isClean(app: AppId) = app in exempt
}
