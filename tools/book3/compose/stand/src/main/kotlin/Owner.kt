@file:Suppress("PackageDirectoryMismatch", "unused", "UNUSED_PARAMETER")

package androidx.lifecycle.compose

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Resumed

@Composable
fun rememberLifecycleOwner(maxLifecycle: Lifecycle.State = Lifecycle.State.RESUMED): LifecycleOwner = Resumed
