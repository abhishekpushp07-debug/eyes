# Conversation scroll benchmark

Use the benchmark-only build on a physical device. Select the intended refresh rate in the device settings and verify the display is running at 60 Hz on the floor device or 120 Hz on the reference device. Use the same 2,000-row synthetic conversation in both runs. It must include varied text, emoji, pills and attachment placeholders. Keep production titles and accounts off the benchmark target.

The benchmark build has a separate activity for this test. It opens the reversed conversation at its midpoint, leaving enough history for flings in both directions. The app uses a non-debuggable, profileable build. The Android library runs its instrumentation harness in a separate process. Neither the activity nor the sample rows ship in the ordinary debug or release builds.

Choose the physical device through `ANDROID_SERIAL`, then install and select the matching app.

```sh
./gradlew :app:installBenchmark
export CHAT_PACKAGE="$(sed -n 's/^studio.applicationId=//p' gradle.properties)"
export CHAT_ACTION="$CHAT_PACKAGE.action.CHAT_SCROLL"
export CHAT_LIST_ID=chat_timeline
```

When overriding `studio.applicationId` at build time, use that value for `CHAT_PACKAGE` before setting `CHAT_ACTION`. Run `tools/device/bench-chat.sh floor` or `tools/device/bench-chat.sh reference` from the checkout. The scenario opens that route, performs five upward and five downward flings, and collects AndroidX frame timings. The script requires exactly one fresh JSON report under `benchmark/build/outputs`. Existing results can be checked again by passing their JSON path as a second argument.

The checker pools raw frame samples, takes the nearest-rank 95th percentile of CPU frame duration, and counts positive deadline overruns. A missing frame-overrun metric requires a device with Android frame deadlines. No missing sample becomes a zero. Compare against 16.6 ms and 1% on the floor tier, 8.3 ms and 0.5% on the reference tier. Keep raw traces local. Record the actual device, refresh rate, commit and four printed values in the phase report.

Both tiers are pending physical-device verification.
