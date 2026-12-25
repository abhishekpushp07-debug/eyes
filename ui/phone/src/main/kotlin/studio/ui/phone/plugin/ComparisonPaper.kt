package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentMap
import studio.engine.query.ArgumentFile
import studio.kernel.Lexicon

/** A read-only rendering of a revealed document. Both columns reserve the same number of pages. */
@Immutable
public class ComparisonPaper(
    public val details: PersistentMap<String, String>,
    public val pages: Int,
    public val draw: @Composable (Int) -> Unit,
)

public typealias PaperSource = (ArgumentFile, Lexicon) -> ComparisonPaper?
