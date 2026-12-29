package studio.surfaces.bench

import androidx.compose.runtime.Composable

/** A desk has no volume keys and no screen reader: only the title and the player give a reason here. */
@Composable
internal fun rememberWordReasons(titleSilent: Boolean, asked: Boolean): WordReasons = WordReasons(titleSilent, asked = asked)
