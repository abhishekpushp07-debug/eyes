package studio.surfaces

/** Bind to the surface's existing action handlers so pointer and speech use the same confirmation path. */
internal data class SpokenAction(
    val label: String,
    val activate: () -> Unit,
)

internal class CompareDescriptions<Place>(
    val earlier: String,
    val later: String,
    places: List<Pair<Place, String>>,
    elsewhere: String,
    placeRing: (Place?) -> Unit,
) {
    val choices =
        places.map { (id, label) -> SpokenAction(label) { placeRing(id) } } +
            SpokenAction(elsewhere) { placeRing(null) }
}

internal data class SpokenClaim(
    val action: SpokenAction,
    val selected: Boolean,
)

internal fun <Claim> spokenClaims(
    claims: List<Pair<Claim, String>>,
    current: Claim?,
    select: (Claim) -> Unit,
): List<SpokenClaim> =
    claims.map { (claim, label) ->
        SpokenClaim(SpokenAction(label) { select(claim) }, current == claim)
    }

internal data class SpokenSlot(
    val label: String,
    val moves: List<SpokenAction>,
)

internal class SpokenSequence(
    labels: List<String>,
    moveLabel: (String, String) -> String,
    move: (Int, Int) -> Unit,
    commitLabel: (List<String>) -> String,
    commit: () -> Unit,
) {
    val slots =
        labels.mapIndexed { from, label ->
            val moves =
                labels.indices.filter { it != from }.map { to ->
                    SpokenAction(moveLabel(label, labels[to])) { move(from, to) }
                }
            SpokenSlot(label, moves)
        }
    val submit = SpokenAction(commitLabel(labels), commit)
}

internal fun spokenBlanks(
    values: List<String?>,
    announce: (Int, Int, String?) -> String,
    openBank: (Int) -> Unit,
): List<SpokenAction> =
    values.mapIndexed { index, word ->
        SpokenAction(announce(index.inc(), values.size, word)) { openBank(index) }
    }
