# Compose without Android

This computer cannot reach Google's Maven, so no Android module compiles here. This separate Gradle build compiles the real
sources of `:kernel :script:model :engine :ui:kit :ui:phone :ui:testkit :media:video :surfaces :apps:files :apps:photos` for the desktop JVM and draws composables into
PNG files with the fonts of a phone. Everything comes from Maven Central.

    tools/book3/look.sh :surfaces:compileKotlin                                      type-check, about 15 seconds
    tools/book3/look.sh :surfaces:test --tests '*RecordPageShotsTest' -Pout=/tmp/x   run a test, its pictures go to /tmp/x
    ... -Pdensity=1                                                                  pixels per dp, 2 if left out

**What it is worth.** A type error here is one on Android. A picture shows layout, type and colour as Robolectric's do (compared on
`cross-claims` and `cross-order`: the same but for one pixel of height and the 600 weight). It replaces nothing: a check of kind SHOT
stays `pending-build` until the Android build has drawn it.

**How.** JetBrains' Compose 1.8.2 is the last one whose runtime does not come from Google; ours is 1.13. The few newer calls our
sources make have thin stand-ins.

| Place | Holds |
|---|---|
| `stand/` | stand-ins for `android.*`, `androidx.activity`, `androidx.lifecycle`, Robolectric's runner and newer Compose calls |
| `collection/` | `androidx.collection`, compiled from the sources JetBrains publishes, and the one class they lack |
| `instead/<module>/` | takes the place of the file with the same path; `Desk.kt` is the virtual-time screen behind the pictures |
| `without.txt` | files left out, with the reason |
| `tests.txt` | test files of the real modules that also run here; a new test must be named |
| `tests/<module>/` | test helpers that need Android views, with the same calls on a `Desk` |

**What differs.** Newer Compose than 1.8.2 does not exist here (a missing name in a new file is often this). Text grows linearly with
the font scale; a phone lets large text grow less, so here it is the worst case. No insets, no back key, no glass, no keyboard.
