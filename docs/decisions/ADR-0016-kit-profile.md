# ADR 0016. Reuse Studio’s typed phone profile in the UI kit

## Decision

The kit exposes the kernel’s checked values, diagnostics and lexicon. Its theme
accepts the script model’s immutable phone profile directly. Allow the kit to
depend on `:kernel` and `:script:model` through its API for those signatures.

Keep the existing Compose Foundation and UI text stack. UI text already brings
Emoji2 to the Android runtime. Use the platform fonts and the default EmojiCompat
integration. No font, bitmap, player or engine dependency enters the kit.

Use the catalog’s existing Activity Compose artifact to host a real Compose
view under Robolectric. Expose its predictive back handler to the kit’s sheet
implementation through a production dependency when the theme lands.

## Consequences

The compiler and the kit share one profile format and one diagnostic vocabulary.
The model stays pure Kotlin. A change to the profile’s public shape also requires
the theme contract tests to pass. The module graph still excludes the compiler,
the engine and Material from the kit.
