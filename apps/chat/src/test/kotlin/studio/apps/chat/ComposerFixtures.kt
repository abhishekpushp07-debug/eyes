package studio.apps.chat

import studio.apps.chat.composer.ComposerStyle
import studio.apps.chat.composer.ComposerWords
import studio.apps.chat.composer.composerStyle
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

internal val sampleWords = ComposerWords("Message", "Send", "Complete") { "Your message, $it" }

internal fun sampleComposer(dark: Boolean): ComposerStyle =
    (if (dark) ColorTokens.Dark else ColorTokens.Light).composerStyle(TypeTokens.Default)
