# Check account services on two phones

P44.24 · pending-live

The owner or an authorized tester runs this procedure against an approved
test release. Use a disposable tester profile and test progress. The last
step removes its cloud copy. Stop on an unexpected account, title, release
or existing save. Never clear another player's data to prepare the run.

## Prepare the console

1. Create the game entry for the approved test title. Match the intended
   project and environment before changing anything.
2. Link the test app. Check its application ID and the approved release
   signing identity against the build. Confirm that the build takes the
   public project ID for this same game from `ops/play.toml`. Leave that
   setting pending until the owner verifies the ID.
3. Enable saved games for this game. Verify that the test build uses the
   intended title slot and presents conflicts for a player decision.
4. Create the achievements using the exact IDs in the approved title's
   achievements file. Check the full list for missing or duplicate IDs.
   Choose one reachable, unearned achievement for this run.
5. Add the authorized tester accounts and verify access to the same
   release and game services. On both phones select the **same** tester
   profile. Use private run labels A and B for the two installations.

Keep a separate private setup record of the checks, release version,
operator, date and outcome. Keep credentials, signing material, names,
account identifiers, notifications and save content out of the evidence.
The eight captures below come from the phones. Console images and the
six delivery checks from P43.23 are separate.

## Prepare the phones

Use the same approved build and title edition on both phones. Begin with
two clean installations, an empty test cloud slot and no restored device
backup. Record a private run ID, UTC times, models, OS versions, release
version and test title. Leave B unopened until A's upload is confirmed.
Use a connection with the necessary episode units available. Record each
observation as it happens. A still image alone cannot establish timing,
absence throughout play, or the number of prompts shown.

## 1. Observe sign-in on A

Cold-start A online. Touch no sign-in control. Confirm the existing tester
profile signs in automatically. Record the startup sequence and whether any
tap was required. Capture the signed-in state, with identifying details
excluded, as `01-A-start-signed-in.png`.

## 2. Earn an achievement during play on A

Play through the chosen earning event. Watch from before the event until
leaving the session. Record any banner, overlay or interruption. Capture
the uninterrupted game surface at the event as `02-A-play-uninterrupted.png`.
Frame the relevant controls without revealing story text or choices.

## 3. Check permission and save on A

Finish Episode 1. Confirm the first cloud question comes only after
completion. Accept on this installation. Capture the enabled progress
setting as `03-A-cloud-enabled.png`. Note the local episode and progress.
Close the session and background the app online at an eligible moment.
Allow at least a minute after any prior upload attempt. Verify the provider
accepted that revision before opening B. A switch alone proves no transfer.

## 4. Check the title page on A

Return to the title page. Confirm the achievement link appears there and
open it from that page. Verify the expected unlock. Capture the earned
entry as `04-A-achievement-earned.png`. Record both the page of origin and
the first moment any platform notice appeared. An interruption during
play fails step 2 even if the unlock later appears here.

## 5. Restore on B

Cold-start B online without pressing sign-in. Confirm the same tester
profile. Require a separately authorized read for a fresh installation.
Never infer this authority from sign-in. If it is unavailable or the app
requires upload consent to look up the offer, stop and record the gap.
Before beginning a local story, check the welcome offer against
A's episode, progress and last-played information. Capture the offer as
`05-B-restore-offer.png`. Choose to continue. Wait for any required pack,
verification and installation. Check the restored checkpoint matches A.
Confirm that B obtains its own upload permission after Episode 1 is
complete. Accept there separately. Sign-in and restore grant no upload
permission. Stop if the two phones lack a common verified checkpoint.

## 6. Create a real conflict offline

Disconnect both phones before either advances. From that shared point,
make different choices on A and B. Confirm each has saved locally. Close
both sessions. Keep B offline while A reconnects and uploads its changed
progress at the next eligible episode end or background event. Verify the
upload, then leave A idle. Reconnect B and start the app. At the title
page expect exactly one question, two equally presented summaries and
no automatic replacement. Capture it before choosing as
`06-B-two-stories.png`. Choose A's cloud copy on B. Check that B kept
its own unchosen copy aside and that the selected progress now matches A.

## 7. Confirm removal on B

Keep both local saves unchanged. In B's account settings request deletion
for this test title. Verify the wording identifies the cloud copy and
preserves progress on the phone. Capture the question before pressing
confirm as `07-B-delete-confirmation.png`. Confirm once. Check that B's
local progress remains and record the result. A cancelled action, a stale
reply or a hidden button cannot establish removal.

## 8. Verify removal independently on A

Without advancing either save, start a fresh online visit on A for the
same profile and title. Require a new successful provider lookup showing
the snapshot is absent. Verify A can still continue locally. Capture the
refreshed account view as `08-A-cloud-removed.png`. Record the independent
lookup result and both phones' local checkpoints alongside it. An offline
or unknown response leaves removal unverified. If the UI cannot show the
result, keep the proof open and record the limitation.

## Close the run

Keep all eight private files together with their observations. Record a
failure or an incomplete step explicitly. Stop before any dependent step
if its prerequisite failed. Leave the run pending-live until the integration
owner reviews the evidence, records the observed outcome and names all
eight actual captures in the authorized ledger. Never substitute simulated
screens, captures from another release or the expected filenames alone.
