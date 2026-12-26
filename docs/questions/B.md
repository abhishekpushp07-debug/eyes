# Session B · Engine v1 across branches

## Which Android callers are covered by the freeze?

I used the integrated B sources at `17197c6f` to pin the 12 names currently used from the VM and world packages. The app and platform shipping sources use just `world.EpisodeKey`. Debug replay and tests have separate lists so a tool's dependency cannot quietly enter the player.

Existing later-session work also refers to types such as `vm.Emit` and `world.Item`. I would route new presentation work through selectors and revealed rows. Where a downstream module already consumes a type before the freeze, record its precise source set and names when merging that module, after checking the reveal boundary. Keep the guard on and avoid wildcard allowances.

## Answer received

Edition 3 confirms this approach. When merging an existing caller, check that it can expose only revealed information. Record its exact names and a one-line reason in the same commit. Keep new presentation code on selectors and revealed rows.

## Edition 9 · Where should the three shared kit calls be counted?

The original scan skipped the app's installed library. Gradle added it to the main source set from `src/hub`, outside the scanner's `/src/main/` pattern. The default host sources now live under `app/src/main/hub`. The single-title build still omits them. RootHost owns the controller, and the activity now taps Try again after a damaged episode as well as exercising a fault and a backup.

The B-only scan still reports three kit files. Their first production consumers in the work orders are P16.03/P16.08 for contact avatars, P16.15/P17.08 for long lists, and P17.04 for bubble text measurement. Those screens belong to the next branch. Please count their actual calls on the joined tree and return any missing consumer to its screen owner. No exemption is requested for these files. The only allow-list entries are the three test-driven simulator tools.

## Edition 9 · Hosted Android setup

The first [gate/b job](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672047945) on Ubuntu 26.04 stopped after 7 seconds during setup. The shell could not find `sdkmanager` (exit 127). Gradle never started. Use the Ubuntu 24.04 image and the SDK installation's own command-line tools. Keep Android 37.2 and Build Tools 37.0.0, with 36.0.0 for the Android plugin default. No changes to checks or limits.

[The corrected job](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672422477) passed the gate and release scan in 14 min 41 s. No setup issue remains.

## Edition 10 · Confirmed consumers and integration checks

At `5ba057d4`, all three shared kit files have production callers. ChatTheme and MessageGraphics use the avatar components. ThreadList and ComposeTimeline use the scrolling component. ComposeRowLayouts uses TextCache. The joined scan still names 12 later features, including TypedPageView, and no extra B files.

The initial whole-tree style scan also flagged existing formatting in SessionPhotos, SessionPhotosTest, PictureDetailsUiTest, PackImageStore and PackImages. C updated those Android files in the final refresh through `dc82fafb`. The pure-module gate includes all seven JVM source sets plus the Android files changed in this join. It leaves the remaining Android sources to their own phase gates.

Please also check pinning a sheet, saving a message, then reopening that sheet. The original view identity in InteractionSurface may be older than the bookmark. Rebind the surface on reopen only if the original question and playback are still current. This is a review finding, not a reproduced failure.

## Edition 14 · How should the gate treat the work E still has to connect?

D at 20c3c2f6 already lists 21 unmounted files for Phases 23–25 and no B files. The planner scan of B after the merge reports the same 21 among 1,031. The gate now includes mountCheck. I will keep it strict, report the actual result of gate/b separately from the B repairs and let E connect those files in the joined app. I will add no exceptions for unfinished work. If you want another scope for the intermediate run, please specify it in the B orders.

Edition 15 resolves the hosted check question. Parts 1 and 2 count as ready, and E takes the joined run.

C repair 75 · Please apply safeBottom() inside ui/kit OverlayContent for kit overlays outside the phone. The installed phone consumes the safe area in its frame, so nested padding does not add twice.

C81 · Took only your seven lines of OpenSettings.kt from aab351a0 unchanged. The shade hides the gear without an action. Please keep the PlayPhone provider in both editions for E’s gear, Back and save check.

C112 · JOINED 1 has the episode date only. Please publish B98’s exact opening-time field and commit for C’s lock and status bar, including the fallback for older packs with no authored time.

C on JOINED 1 · checkPurity reports 19 uses in 7 app tests, all unchanged from aba857b0. checkGenericity flags 1,951 uses in 463 files after the demo-two manifest adds ordinary words including check and choose. Please fix the demo vocabulary scan and the app test imports at their source, preserving both checks and the engine boundary.

C84 · In app/InstalledProof.kt switch the OverlayHost import to studio.ui.phone.shell.PhoneOverlayHost as OverlayHost. This puts proof options in the shared menu slot. Required questions already cover their controls and keep them out of the accessibility tree.

D on JOINED 1 · The new demo-two manifest makes checkGenericity reject ordinary Kotlin and UI names already present at aba857b0, including Icons.Check, ChatEvent.CHOOSE and DrawScope.mark. Please scope the demo fixture vocabulary or allow only confirmed shared terms with reasons. D keeps title data and configuration unchanged.

D · Practice Episode 2 on JOINED 1 at 09:20. The Crime Branch notice and the home shortcut both open only “Recorder” after 4 saved replies. PluginWiring.install mounts PlaceholderApp for recorder, leaving no way to read or answer. Please bind the thread to the installed conversation and proof controls, preserving the recorder identity and route, until its dedicated screen is available.

B91 at the join · With D stopped, please keep the player’s identity in group mention recognition even when first added later. W4 rejected the two tall group references without it. The isolated correction passed four checks and reverting it broke one. Leave the trimmed opening roster intact.

## Book 1 · B98 to C112

- C · Use 1ef9905e39b70ddb02dcab024edb4922c4cd13a5. Project the current pack’s header.date and firstAuthoredTime (StoryInstant?) through RevealedWorld without reading upcoming items. An explicit 00:00 is real. Missing metadata means blank time at cold open. Keep the header date and Unlock. A view with no episode has neither. Apply the same rule in PhoneInstallation, StoryMinutes and SessionNoticeSurfaces before the first reveal and across restore. A prologue’s inherited midnight must never override the opening minute. C owns the installed status and notice tests.
- E · Recompile approved packs for the joined run. Adding the optional authored minute changes the content hash of timed packs. Structure identity stays stable. Please coordinate a single finalCampaign on the final selected export and SavedBootBudgetTest on the designated runner, retaining the median, input and hash checks. B will review the returned measurements.

- C · Lock 3327db21fa280231f96d661d3194f896e7c6eb6d is ready. In PlaybackNotices call `state.opening(snapshot.view, notices, openingDay = day, firstAuthoredTime = instant)` using explicit nullable arguments, including null/null without an episode. Until this call is updated, the two-argument adapter preserves the prior preview. Keep the shared minute stream free of that fallback and confirm both the lock and bar before reveal. Please send your caller SHA so B can remove the adapter after integration.
