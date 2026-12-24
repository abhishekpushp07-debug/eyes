# Phase 12 · Phone interface kit

## Kit inventory

| Group | Named tokens |
| --- | ---: |
| Colours | 24 |
| Typography | 8 |
| Dimensions | 10 |
| Shapes | 4 |
| Motion | 10 |
| Haptics | 7 |
| Sound cues | 13 |
| **Total** | **76** |

The kit has 16 named public component functions, 2 overlay models, 31 vector icons and 14 debug gallery samples. Overloads count once. Theme and reduced-motion variants share token names.

The component functions are `Avatar`, `Badge`, `Banner`, `GroupAvatar`, `Icon`, `OptionChip`, `OverlayHost`, `Pill`, `Pressable`, `PrimaryButton`, `QuietButton`, `SecondaryButton`, `StudioLazyColumn`, `Surface`, `Text`, `Toast`.

## JVM checks and visual comparisons

The supplied testDebugUnitTest XML covers 37 tests in 24 suites with 0 failures, 0 errors and 0 skipped.

| Kit goldens | Images | Bytes | Largest image in bytes |
| --- | ---: | ---: | ---: |
| Gallery matrix | 84 | 998,841 | 32,155 |
| Motion strips | 10 | 53,974 | 8,316 |
| Component and layout tests | 26 | 373,597 | 44,699 |
| Total | 120 | 1,426,412 | 44,699 |

The gallery matrix covers 84 of 84 theme and scale combinations. The motion set covers 10 of 10 normal and reduced-motion strips. Images at or above 60,000 bytes total 0.

Roborazzi reports 120 unchanged images out of 120 stored in the kit. The inventory excludes the separate screenshot-helper module.

## Contrast

| Palette | Text pairs | Weakest pair | WCAG ratio | JVM minimum |
| --- | ---: | --- | ---: | ---: |
| Dark | 74 | `onSurfaceLow` on `bubbleOut` | 6.0121 | 6.012051 |
| Light | 74 | `accent` on `surface3` | 5.4040 | 5.403967 |

The WCAG column uses linearised sRGB luminance from the shipped palette values. Normal text requires 4.5 or higher for AA. The JVM column comes from ColorsTest.

## Compose compiler

The compiler reported 44 public or internal composables, 29 skippable and 0 unstable parameters. 15 non-skippable names match documented exceptions in `config/compose-allow.txt`.

## Release artifact and dependencies

`kit-release.aar` occupies **237,118 bytes**. The AAR and embedded JARs contain 0 font or raster asset entries.

The module graph lists 9 direct production dependencies, including 0 Material artifacts.

- `:kernel`
- `:script:model`
- `androidx.activity:activity-compose`
- `androidx.compose.animation:animation`
- `androidx.compose.foundation:foundation`
- `androidx.compose.runtime:runtime`
- `androidx.compose.ui:ui`
- `androidx.compose:compose-bom`
- `org.jetbrains.kotlin:kotlin-stdlib`

The release runtime graph has 95 distinct requested external coordinates and 0 Material matches. Constraints are excluded.

## Release checks

The following checks still need evidence or review.

- No successful full gate with verifyShots and composeReportCheck was supplied.

## Device review

Pending device review. Open the debug gallery on a phone and switch between the default look and Tareekh’s profile. Record the owner’s one-sentence verdict on whether it feels like a real phone.


## Integration checks

A second test traversed all 14 gallery samples and checked both dimensions of every clickable semantics node. It covered 22 targets and required at least 48 dp in each axis. The held-press tests drive a real interaction and require the pressed pixels to differ from rest. Four button and reply images were corrected after that assertion uncovered timing-dependent captures. The original play-control pressed image remains unchanged.

The phase originally had a separate design draft with local screenshots. The numbers here describe the sources and baselines integrated with the app shell. The test helper also verified 4 matrix captures and 3 distinct time samples. The release APK measured 676,451 bytes before the shell integration. The Android package analyzer reported 0 gallery classes. A temporary unstable list parameter was rejected by name. The probe is absent from the integrated tree.

The initial fresh checkout caught formatting in the text layout probe. Formatting then passed on 593 Kotlin files. The next run reported 2 complexity findings. Isolated Detekt checks confirmed both fixes. The campaign timing dependency and phone review are still open.
