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

All 38 kit tests in 24 suites passed with 0 errors and 0 skipped. The screenshot helper passed 4 more tests, including 3 matrix checks.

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

The WCAG column uses linearised sRGB luminance from the shipped palette values. Normal text requires 4.5 or higher for AA. The JVM column comes from ColorsTest. An independent calculation also found a minimum contrast of 6.5087 for white initials across the 8 avatar colours.

## Compose compiler

The compiler reported 44 public or internal composables, 29 skippable and 0 unstable parameters. 15 non-skippable names match documented exceptions in `config/compose-allow.txt`.

## Release artifact and dependencies

`kit-release.aar` occupies **240,898 bytes**. The AAR and embedded JARs contain 0 font or raster asset entries.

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

## Compose performance review

The Session B reviewer applied the Jetpack Compose performance checklist to 26 Kotlin files in the kit and debug gallery. The review covered state, measurement, lazy lists, motion, effects, drawing and custom modifiers.

- The compiler marked all four primitives restartable and skippable. A press left the label at one composition. Press, badge and sheet animations read changing values in graphics layers.
- The list requires keys and content types. Moving 20 rows in a 1,000-row list preserved the overlapping rows. Editing a single row recomposed only that row.
- Measuring 300 messages twice produced 300 misses followed by 300 hits. The width change missed the cache. Icons are lazy and the avatar draws its silhouette with primitive shapes.
- The frame measures the phone column against the current window. The inset test cleared bars, a corner cutout and the keyboard without summing overlapping insets.
- Detection of a half-open phone is deferred beyond Book 1. Tests for both hinge orientations cover the pure geometry.
- The reviewer checked all 120 kit images and all 8 helper images. The 84 gallery captures passed layout and touch checks through 1.5× text. The interactive samples expose 22 targets of at least 48 dp in both directions.

These JVM checks measure recomposition and layout. Device testing is still needed to measure frame times.

## Release checks

After the Phase 13 player checks, APK Analyzer inspected a signed test package of the integrated code. It contained 2,977 classes in a single 2,271,548-byte DEX and no gallery classes. The normal release still rejects the placeholder icon. See the [Phase 13 report](phase-13-report.md) for the private trial and its disposable identity.

See the [ledger](../ledger.csv) for the integrated phase gate and the phone review.

## Device review

Pending. Launch the debug gallery from the phone shortcut after the first app launch. Compare the default profile with Tareekh and record the owner’s one-sentence verdict on whether it feels like a real phone.

## Phase gate

The integrated gate passed in 22 seconds. It verified the ledger, Compose reports and screenshots. The debug gallery still needs a phone launch and the owner’s rating.

## Follow-up from the Phase 13 player check

- P12.09. `Pressable.kt` observes the first unconsumed touch without stealing the gesture from the grid. The new `BasicsTest.kt` case caught the old delay at 16 ms. The repaired version changed the first frame with one label composition and no extra placement. Dragging scrolled the grid and cancelled the press with zero clicks or ticks. All three control images still match.
- P12.22. An edit to a controller produced an empty hub inventory. `StudioAndroidComposePlugin.kt` now applies the full-module setting after the Kotlin plugin has configured the task. Two compiler runs separated by a single non-UI change produced the same counts. Both reported 17 app, 12 hub and 44 kit composables, all with zero unstable parameters.
