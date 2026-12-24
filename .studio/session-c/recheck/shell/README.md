# Phone verification

The tests used a disposable checkout at `0897faba7bca9eeddd2cedf0ea7df3d28e42ef13`. Each public change was applied in isolation with the preceding phone fixes. The handoff manifest records the exact Kotlin files added to Session C. The private engine bridge adds no public getter. Keep it in a disposable checkout.

## Reproduction on the integrated branch

1. Restore the session inputs and the three test resources described in the handoff. Use JDK 21 and the project Android SDK.
2. From the disposable project root, set `REVIEW` to the absolute path of this directory. While holding the shared Gradle lock, run the following sequence.

```sh
bash "$REVIEW/private/prepare"
cp "$REVIEW/private/"*Test.kt ui/phone/src/test/kotlin/studio/ui/phone/
./gradlew --offline :ui:phone:testDebugUnitTest \
  --tests '*MountedNavigationTest' --tests '*NavigationDigestTest' \
  --tests '*ShellFrameReviewTest' --tests '*ShadeFrameReviewTest' --tests '*ShellLargeScreenShotsTest' \
  --tests '*ShellInputTest' --tests '*ShellPerfTest' --tests '*NotifyShotsTest' \
  --tests '*ShadeShotsTest' --tests '*ShadePullTest' --tests '*StatusBarShotsTest'
```

The replays use actual Compose views with deterministic virtual frames, Robolectric and a synthetic session. The private observer samples the engine world hash and journal at each of the same 15 checkpoints as the mounted walk. Its activity is reconstructed from a snapshot. No process is killed. The inputs simulate IME insets. They do not install an Android keyboard.

Review `ui/phone/build/reports/shell-verified` using the supplied frame inventory. The shell comparison uses two independent mounts of each of six screens in two sizes and two themes. All 24 saved synthetic renders kept their SHA-256 digests after the shade control changed. Three additional images in `ui/phone/build/reports/shade-verified` cover empty, grouped and half-open states. Use the integrated title and the released motion specification for final acceptance. Any GPU, real phone, production comparison or title registry work remains open.
