package studio.ui.kit

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.Lexicon
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.ui.kit.components.PressIndication
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.Dimens
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.MotionTokens
import studio.ui.kit.tokens.Shapes
import studio.ui.kit.tokens.Sounds
import studio.ui.kit.tokens.TypeTokens

private const val DEFAULT_SCALE = 1f
private val LocalColors = staticCompositionLocalOf { ColorTokens.Dark }
private val LocalType = staticCompositionLocalOf { TypeTokens.Default }
private val LocalDimens = staticCompositionLocalOf { Dimens }
private val LocalShapes = staticCompositionLocalOf { Shapes }
private val LocalDark = staticCompositionLocalOf { true }
private val LocalReduceMotion = staticCompositionLocalOf { false }
private val LocalMotion = staticCompositionLocalOf { MotionTokens.Default }
private val LocalHaptics = staticCompositionLocalOf { Haptics }
private val LocalSounds = staticCompositionLocalOf { Sounds }
private val LocalProfile = staticCompositionLocalOf<PhoneProfile?> { null }

/** The phone host supplies the title pack's lexicon; without one all built-in words are there. A profile is styling. */
public val LocalStudioLexicon: ProvidableCompositionLocal<Lexicon> = staticCompositionLocalOf { Words.of(null) }

public object Studio {
    public val colors: ColorTokens
        @Composable @ReadOnlyComposable
        get() = LocalColors.current

    public val type: TypeTokens
        @Composable @ReadOnlyComposable
        get() = LocalType.current

    public val dimens: Dimens
        @Composable @ReadOnlyComposable
        get() = LocalDimens.current

    public val shapes: Shapes
        @Composable @ReadOnlyComposable
        get() = LocalShapes.current

    public val dark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalDark.current

    public val reduceMotion: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalReduceMotion.current

    public val motion: MotionTokens
        @Composable @ReadOnlyComposable
        get() = LocalMotion.current

    public val haptics: Haptics
        @Composable @ReadOnlyComposable
        get() = LocalHaptics.current

    public val sounds: Sounds
        @Composable @ReadOnlyComposable
        get() = LocalSounds.current

    public val profile: PhoneProfile?
        @Composable @ReadOnlyComposable
        get() = LocalProfile.current

    public val lexicon: Lexicon
        @Composable @ReadOnlyComposable
        get() = LocalStudioLexicon.current
}

@Composable
public fun StudioTheme(
    profile: PhoneProfile? = null,
    dark: Boolean = true,
    textScale: Float = DEFAULT_SCALE,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = remember(profile, dark) { profile.colors(dark) }
    // Keep the platform's own density and font scaling. Apply only the in-app preference here.
    val type = remember(textScale) { TypeTokens.atScale(textScale) }
    val motion = if (reduceMotion) MotionTokens.Reduced else MotionTokens.Default
    val press = remember(motion) { PressIndication(motion.press) }
    CompositionLocalProvider(
        LocalIndication provides press,
        LocalColors provides colors,
        LocalType provides type,
        LocalDimens provides Dimens,
        LocalShapes provides Shapes,
        LocalDark provides dark,
        LocalReduceMotion provides reduceMotion,
        LocalMotion provides motion,
        LocalHaptics provides Haptics,
        LocalSounds provides Sounds,
        LocalProfile provides profile,
    ) {
        Box(press.observer, propagateMinConstraints = true) { content() }
    }
}

/** Another phone within the theme of the title: colours of its own. Text size, motion and touch stay the player's. */
@Composable
public fun PhoneTheme(
    profile: PhoneProfile,
    content: @Composable () -> Unit,
) {
    val colors = remember(profile) { profile.colors(profile.dark) }
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalDark provides profile.dark,
        LocalProfile provides profile,
        content = content,
    )
}

private fun PhoneProfile?.colors(dark: Boolean): ColorTokens {
    val base = if (dark) ColorTokens.Dark else ColorTokens.Light
    return if (this == null) base else base.withOverrides(tokens).value
}
