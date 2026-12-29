package studio.kernel

// Raise EngineApi if an older player cannot play a new title. Raise PackFormat or
// SaveFormat for incompatible layout changes to the corresponding stored data.
public object EngineApi {
    public const val CURRENT: Int = 1
}

public object PackFormat {
    public const val CURRENT: Int = 1
}

public object SaveFormat {
    public const val CURRENT: Int = 3
}

public object Compat {
    public fun checkTitle(requiredEngineApi: Int): Outcome<Unit> {
        if (requiredEngineApi <= EngineApi.CURRENT) return Outcome.Ok(Unit)
        val problem =
            Problem(
                ProblemCode.PACK_ENGINE_TOO_OLD,
                Severity.ERROR,
                "Title requires engine API $requiredEngineApi, player supports ${EngineApi.CURRENT}",
            )
        return Outcome.Err(listOf(problem))
    }
}
