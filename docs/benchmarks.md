# Conversation scroll benchmark

Use the benchmark-only build on a physical device. Select the intended refresh rate in the device settings and verify the display is running at 60 Hz on the floor device or 120 Hz on the reference device. Use the same 2,000-row synthetic conversation in both runs. It must include varied text, emoji, pills and attachment placeholders. Keep production titles and accounts off the benchmark target.

Install the separate, non-debuggable, profileable benchmark player when the host supplies the synthetic route. The Android library uses a debug instrumentation harness in a separate process. Export `ANDROID_SERIAL`, `CHAT_PACKAGE`, `CHAT_ACTION` and the list's `CHAT_LIST_ID`. Run `tools/device/bench-chat.sh floor` or `tools/device/bench-chat.sh reference` from the checkout. The scenario opens that route, performs five upward and five downward flings, and collects AndroidX frame timings. The script requires exactly one fresh JSON report under `benchmark/build/outputs`. Existing results can be checked again by passing their JSON path as a second argument.

The checker pools raw frame samples, takes the nearest-rank 95th percentile of CPU frame duration, and counts positive deadline overruns. A missing frame-overrun metric requires a device with Android frame deadlines. No missing sample becomes a zero. Compare against 16.6 ms and 1% on the floor tier, 8.3 ms and 0.5% on the reference tier. Keep raw traces local. Record the actual device, refresh rate, commit and four printed values in the phase report.

Both tiers are pending physical-device verification. The runner and scenario compile independently. The benchmark player and route are still required before running the scenario.
