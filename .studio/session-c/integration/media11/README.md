# Private media probes

In a disposable clone of the P11 integration commit, copy the contents of probe/app/ to app/ and append probe/app-test-only.gradle.kts to app/build.gradle.kts. Run the two named app unit tests AppAvatarProbeTest and AppAudioProbeTest. Never commit the test overlay or the temporary Gradle edit. Restore the session inputs first.

The baseline TSV covers 30 chat cases, two app probes and 23 earlier media cases before the new privacy and pause guards. Use ../combined-checks.tsv for the affected cases rerun after both changes. Its counts overlap the baseline. The app probes cover the downstream native image cache and playback authorization. Mounted controls use recording services. Playback on real hardware and final installation remain open.
