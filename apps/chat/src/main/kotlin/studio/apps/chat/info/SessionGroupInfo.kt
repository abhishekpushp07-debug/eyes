package studio.apps.chat.info

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentSet
import studio.apps.chat.ChatPlugin
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.withSkin
import studio.engine.query.Selectors
import studio.kernel.ContactId
import studio.script.model.ThreadKind

@Immutable
internal data class GroupProfile(
    val label: ThreadLabel,
    val admins: PersistentSet<ContactId>,
) {
    constructor(label: ThreadLabel, admins: Set<ContactId>) : this(label, admins.toPersistentSet())
}

/** Bind only the info route owned by this plugin. Hidden pages do not mount actions or retain scroll. */
@Composable
internal fun ChatPlugin.sessionGroupInfo(
    selectors: Selectors,
    profile: GroupProfile,
    projection: GroupProjection,
    style: RowStyle,
    actions: InfoActions,
) {
    val group = profile.label
    if (group.id !in threads || group.kind != ThreadKind.GROUP) return
    key(selectors, group.id) {
        val pages = remember { selectors.groupInfo(group.id) }
        val info by pages.collectAsStateWithLifecycle(initialValue = null)
        val page = remember(profile, projection, info) { info?.let { projection.render(group, it, profile.admins) } }
        if (page != null) {
            withSkin { groupInfoScreen(page, style, rememberScrollState(), actions) }
        }
    }
}
