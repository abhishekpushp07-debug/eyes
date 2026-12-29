package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A desk has no volume keys and no screen reader: only the title and the player give a reason here. */
@Composable
internal fun rememberWordReasons(titleSilent: Boolean, words: BenchWords): WordReasons =
    WordReasons(titleSilent, readsNotes = words.readsNotes, asked = words.asked)

/** No edge of a desk means "back". */
internal fun Modifier.edgesAreOurs(): Modifier = this
