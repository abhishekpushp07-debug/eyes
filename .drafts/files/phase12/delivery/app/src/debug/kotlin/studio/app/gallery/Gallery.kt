@file:Suppress("ktlint:standard:filename")

package studio.app.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import studio.kernel.AppDispatchers
import studio.kernel.Lexicon
import studio.platform.AssetPackSource
import studio.script.model.Lexicons
import studio.script.model.PhoneProfile
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.gallery.GallerySample
import studio.ui.kit.gallery.GallerySamples

/** This launcher entry exists only in debug builds. It never opens story episodes. */
public class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dispatchers = AppDispatchers(Dispatchers.Main, Dispatchers.Default, Dispatchers.IO)
        val packs = AssetPackSource(applicationContext, dispatchers, release = false)
        setContent { Gallery(packs) }
    }
}

@Immutable
private class Profile(
    val id: String,
    val label: String,
    val phone: PhoneProfile?,
    val lexicon: Lexicon,
)

private val defaultProfile = Profile("", "Default", null, Lexicons.defaults)

@Composable
private fun Gallery(packs: AssetPackSource) {
    val profiles = remember(packs) { mutableStateListOf(defaultProfile) }
    var profileId by rememberSaveable { mutableStateOf(defaultProfile.id) }
    var dark by rememberSaveable { mutableStateOf(true) }
    var reduced by rememberSaveable { mutableStateOf(false) }
    var scale by rememberSaveable { mutableStateOf(NORMAL) }
    LaunchedEffect(packs) {
        for (id in packs.titles()) {
            val pack = packs.title(id).getOrNull() ?: continue
            val labels = Lexicons.layered(pack.lexicon).value
            profiles.add(Profile(id.value, pack.catalog.name, pack.manifest.phone, labels))
        }
    }
    val active = profiles.firstOrNull { it.id == profileId } ?: defaultProfile
    CompositionLocalProvider(LocalStudioLexicon provides active.lexicon) {
        StudioTheme(active.phone, dark, scale, reduced) {
            GalleryPreview {
                Controls {
                    for (profile in profiles) {
                        Choice(profile.label, profile == active) {
                            profileId = profile.id
                            dark = profile.phone?.dark ?: true
                        }
                    }
                }
                Controls {
                    SecondaryButton(if (dark) "Dark" else "Light", { dark = !dark })
                    SecondaryButton("Text ×$scale", { scale = nextScale(scale) })
                    SecondaryButton(if (reduced) "Reduced motion" else "Full motion", { reduced = !reduced })
                }
            }
        }
    }
}

@Composable
internal fun GalleryPreview(controls: @Composable () -> Unit) {
    var sample by rememberSaveable { mutableStateOf(GallerySample.CHAT) }
    BackHandler(enabled = sample != GallerySample.CHAT) { sample = GallerySample.CHAT }
    val size = Studio.dimens
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0).windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = size.maxContentWidth).fillMaxWidth().padding(top = size.space12),
            verticalArrangement = Arrangement.spacedBy(size.space8),
        ) {
            Text("Studio gallery", Modifier.padding(horizontal = size.space12).heading(), Studio.type.header)
            controls()
            Controls {
                for (entry in GallerySample.entries) {
                    Choice(entry.title, entry == sample) { sample = entry }
                }
            }
        }
        key(sample) {
            Box(
                Modifier.weight(FULL).widthIn(max = size.maxContentWidth).verticalScroll(rememberScrollState()),
            ) {
                GallerySamples(sample)
            }
        }
    }
}

@Composable
private fun Controls(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space12),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        content()
    }
}

@Composable
private fun Choice(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val modifier = Modifier.semantics { selected = active }
    if (active) PrimaryButton(label, onClick, modifier) else QuietButton(label, onClick, modifier)
}

private const val NORMAL = 1f
private const val LARGE = 1.3f
private const val ACCESSIBLE = 1.5f
private const val FULL = 1f

private fun nextScale(scale: Float): Float =
    when (scale) {
        NORMAL -> LARGE
        LARGE -> ACCESSIBLE
        else -> NORMAL
    }
