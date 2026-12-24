package studio.apps.ledger.page

import androidx.compose.runtime.Immutable
import java.util.Collections

/** Preserve the title's seeded order. Selecting a chip never consumes it. */
@Immutable
internal class WordBank(
    seeded: List<String>,
    unknown: String,
) {
    val chips: List<String> = Collections.unmodifiableList(seeded.filter { it != unknown } + unknown)
}
