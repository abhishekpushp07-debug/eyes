package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.label
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The screen a scene stands on, with the words of a language. */
@Composable
internal fun fieldDesk(
    locale: String = "en",
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides Words.of(locale)) {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { content() }
    }
}

/** 360 dp by 640 with letters half as large again. What does not fit here is out of reach for somebody. */
@Composable
internal fun tightDesk(content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density, ShotConfig.ACCESSIBLE_FONT)) {
        // The view itself is larger, and it would stretch its only child to its own size.
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.size(ShotConfig.PhoneSmall.widthDp.dp, ShotConfig.PhoneSmall.heightDp.dp).clipToBounds()) {
                fieldDesk(content = content)
            }
        }
    }
}

/** The whole button is on the screen and large enough for a finger. The screens of these tests have one pixel for a dp. */
internal fun SpokenScreen.assertInReach(label: String) {
    val button = nodes().single { it.label == label && it.config.getOrNull(SemanticsProperties.Role) != null }
    val place = button.boundsInRoot
    assertEquals(button.size.toSize(), place.size, "$label is cut off")
    assertTrue(place.minDimension >= FINGER, "$label: $place")
}

/** 360 dp and tall, dark and light, at font 1.0 and 1.5. */
internal fun fieldShots(
    name: String,
    scales: List<Float> = listOf(PLAIN, ShotConfig.ACCESSIBLE_FONT),
    content: @Composable () -> Unit,
) {
    for (size in listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)) {
        for (dark in listOf(true, false)) {
            for (scale in scales) {
                Shot.capture(name, size.copy(dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) { fieldDesk(content = content) }
                }
            }
        }
    }
}

private const val PLAIN = 1f
private const val FINGER = 48f
