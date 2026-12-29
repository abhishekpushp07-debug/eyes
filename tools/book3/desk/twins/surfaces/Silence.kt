package studio.surfaces.bench

import androidx.compose.runtime.Composable

/** Nobody turns a volume key or a screen reader on here. */
@Composable
internal fun rememberWordReasons(titleSilent: Boolean, asked: Boolean): WordReasons = WordReasons(titleSilent, false, false, asked)
