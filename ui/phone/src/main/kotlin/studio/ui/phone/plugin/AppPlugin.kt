package studio.ui.phone.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.pack.TitlePack

@Immutable
public data class AppRoute(
    val app: AppId,
    val thread: ThreadId? = null,
    /** Transient message target. The destination must resolve it against its own revealed rows. */
    val at: Long? = null,
)

/** The installation owns the service set. The shell supplies typed routing and selectors. */
public typealias AppPluginHost = PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, *>

@Stable
public interface AppPlugin {
    public val kind: String
    public val defaultIcon: ImageVector
    public val labelKey: String

    @Composable
    public fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    )

    public fun badge(state: SessionState): Int
}

/** An app fills the page. What the phone lays over it keeps clear of the words. */
public val LocalReadingPage: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
