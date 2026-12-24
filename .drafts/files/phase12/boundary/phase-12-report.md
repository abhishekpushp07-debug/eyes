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

The supplied testDebugUnitTest XML covers 34 tests in 22 suites with 3 failures, 0 errors and 0 skipped.

| Kit goldens | Images | Bytes | Largest image in bytes |
| --- | ---: | ---: | ---: |
| Gallery matrix | 84 | 998,841 | 32,155 |
| Motion strips | 10 | 53,974 | 8,316 |
| Component and layout tests | 26 | 374,605 | 45,560 |
| Total | 120 | 1,427,420 | 45,560 |

The gallery matrix covers 84 of 84 theme and scale combinations. The motion set covers 10 of 10 normal and reduced-motion strips. Images at or above 60,000 bytes total 0.

Roborazzi reports 26 unchanged images out of 120 stored in the kit. The inventory excludes the separate screenshot-helper module.

## Contrast

| Palette | Text pairs | Weakest pair | WCAG ratio | JVM minimum |
| --- | ---: | --- | ---: | ---: |
| Dark | 74 | `onSurfaceLow` on `bubbleOut` | 6.0121 | 6.012051 |
| Light | 74 | `accent` on `surface3` | 5.4040 | 5.403967 |

The WCAG column uses linearised sRGB luminance from the shipped palette values. Normal text requires 4.5 or higher for AA. The JVM column comes from ColorsTest.

## Compose compiler

The compiler reported 45 public or internal composables, 30 skippable and 1 unstable parameters. 15 non-skippable names match documented exceptions in `config/compose-allow.txt`.

## Release artifact and dependencies

`kit-release.aar` occupies **237,036 bytes**. The AAR and embedded JARs contain 0 font or raster asset entries.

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

The transitive release runtime check is pending.

## Release checks

The following checks still need evidence or review.

- The supplied kit test run has failures, errors or skipped tests.
- No verification XML for KitShotsTest.
- Roborazzi unchanged records cover 26 of 120 stored kit goldens.
- The supplied Compose report contains a probe or unit-test code.
- No Gradle Compose summary for the kit is available.
- Compose verification requires review.
- The resolved release runtime dependency report is missing or incomplete.
- No successful full gate with verifyShots and composeReportCheck was supplied.

## Device review

Pending device review. Open the debug gallery on a phone and switch between the default look and Tareekh’s profile. Record the owner’s one-sentence verdict on whether it feels like a real phone.
