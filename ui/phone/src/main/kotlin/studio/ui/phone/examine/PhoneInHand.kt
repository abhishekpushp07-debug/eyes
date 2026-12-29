package studio.ui.phone.examine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import studio.ui.phone.shell.PhoneInstallation

/** How the phone in the player's hand is set up. One without a profile of its own is set up like the title says. */
@Composable
internal fun PhoneInstallation.profileInHand(): PhoneProfile {
    val profiles = remember(owner, title) { owner.state.map { it.profile(title) }.distinctUntilChanged() }
    val profile by profiles.collectAsState(owner.state.value.profile(title))
    return profile
}

private fun SessionState.profile(title: TitlePack): PhoneProfile =
    Phones.inHand(this)?.let {
        PhonesTable.TABLE
            .of(title)
            ?.device(it.phone)
            ?.profile
    } ?: title.manifest.phone
