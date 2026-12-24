# Phase 12 verification · blocked

The measurements below come from the isolated design kit with private baselines. P11.25 is still open. The owner's device
assessment remains pending.

| Group | Measured or defined |
| --- | --- |
| Colours | 24 roles per theme, 2 themes |
| Text | 8 styles with explicit line heights |
| Space and corners | 7 steps, 4 cached shapes, 4 surface tiers |
| Motion | 10 named specs with reduced variants |
| Haptic and sound | 7 patterns, 13 cue IDs |
| Artwork | 31 code vectors, 0 packaged bitmaps or fonts |
| Components | 14 named primitives and controls including the overlay host, plus its sheet and dialog |
| Readability | 54 text pairs per theme, minimum ratios 6.25 dark and 5.64 light |
| Release AAR | 202,673 bytes |
| Kit screenshots | 137 images, 1,068,984 bytes total, largest 49,866 bytes |
| Gallery subset | 114 images, 712,591 bytes including the motion strips |
| Matrix helper | 7 additional images, 13,339 bytes |
| Compiler | 45 debug composables, 29 skippable, 0 unstable parameters |

All 25 initial kit tests passed. Image tests used private reference images.
The 16 non-skippable declarations are read-only accessors and value-returning
helpers. The draft records the reason for each exception in `config/compose-allow.txt`.

Production dependencies are the script model (exporting the kernel), Kotlin
stdlib, Activity Compose and the Compose BOM with runtime, UI, Foundation and
Animation. UI Text supplies platform emoji support. Test libraries stay on the
test classpath. The release AAR contains no debug gallery classes. Verification
of the final APK with apkanalyzer is outstanding.

Device review is pending. Compare the default and the first title's profile in
the debug gallery, then record whether each reads as a real phone. No owner
verdict is inferred from screenshots.

## Fresh checkout

The restored draft ran 765 Gradle tasks. Of 682 tests, 679 passed. All 25 kit and 2 testkit tests passed. The screenshot check matched the 137 kit, 7 matrix and 1 smoke references. The compiler report confirmed 45 kit declarations, 29 skippable and zero unstable parameters. Both Kotlin checks passed on 673 files.

An explanatory simulator comment tripped the genericity scan. The comment was reworded and the targeted scan passed all 82 terms. The executable code and scanner are unchanged.

| Open check | Observed | Required |
| --- | --- | --- |
| Episode 1 virtual play | 665,161 ms at NORMAL, longest gap during composition | 840,000–1,320,000 ms and a scripted silence or hold |
| Reference campaign | 400 seasons produced a digest starting with `cc588251` in this restored draft | Match the published `74bc44c2` prefix and the rest of the digest exactly |
| Episode 1 pack read | 25.984 ms median, 19,289 bytes | Below 15 ms, at most 61,440 bytes |

The failed pack budget also failed the P06.22 ledger check. The other five episodes met both budgets. The engine passed 256/257 tests, the simulator 74/75 and the compiler 175/176. The digest mismatch concerns a separate 400-season test. The campaign benchmark completed all 24,000 episode runs in 34.115 seconds. Both default 400-season simulations reported zero faults, soft locks, invariant violations or failed rules.

The proposed engine dump contains 59 public types and passed API comparison in the private checkout. It still depends on the unpublished save interface. The public campaign gate and the device review remain open.
