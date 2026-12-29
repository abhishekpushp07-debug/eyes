# Check delivery through the internal track

P43.23 · LIVE · pending-live

The owner or an authorized helper runs this check with the mini test application. Keep the signed bundle, console access, test accounts and captures in the owner's approved environment. Use a dedicated test application ID and a phone with two clean test profiles or two clean test phones. The two runs must use the same release. Preserve existing saves.

Before starting, check that the release contains day one in the base and day two in an on-demand unit. Use a tester enrolled on the internal testing track. Leave mobile downloads set to ask. Prepare unmetered Wi-Fi and a metered mobile link approved for testing. A local-testing install, a sideload or a debug build with both days included cannot exercise this path.

Create a private evidence folder for this run. Record its run ID, UTC times, test application ID, version code, unit name, phone model, OS version and which profile performed each run. Keep accounts, notifications, invitation links, serial numbers and credentials out of captures. Use the six filenames below. If a screen omits a build identifier, connect it to the installed release in the run notes.

## 1. Release the mini bundle to testers

Check the test application ID and selected track before uploading. Upload the approved mini bundle to the **internal testing track** and make that release available to the assigned testers. Check that the version code matches the bundle. Stop if the destination or release differs.

Save `01-internal-release.png` showing the internal track, build version and release status.

## 2. Install from the store

On a clean test profile, open the enrolled store listing. Install from that listing. Confirm the installed version code against step 1. Keep day two absent before starting play.

Save `02-store-install.png` showing the store listing for the test app with the action to open the installed app.

## 3. Finish day one and watch day two arrive over Wi-Fi

To avoid an early fetch on entry, take the phone offline before opening day one. Finish day one offline. Confirm day two still needs its download, connect to unmetered Wi-Fi and return to the foreground between days. Watch the title page without pressing download. Record the observed states and time until day two is verified and playable. If day two was already present, repeat from a clean profile.

Save `03-wifi-ready.png` showing day one completed and day two ready on Wi-Fi. A progress bar alone leaves this step open.

## 4. Repeat with mobile data and check the question

Use the second clean profile or phone. Install the same release from the store. Before opening day one, turn off Wi-Fi, confirm metered mobile data and check that no standing or one-time approval exists. Finish day one. Confirm that day two has not downloaded. Request day two once. Before agreeing, check the offered size and the choice to use mobile data. If transfer began without permission, record the failure and stop.

Save `04-mobile-question.png` showing the day two prompt with its size and mobile choice. Decline and confirm the unit remains absent. Continue on the Wi-Fi profile.

## 5. Remove the finished unit

On the first profile, play day two to completion. In storage, select day two and remove its downloadable media. Wait for removal to finish. Check that completed history still opens and the media can be requested again. Never remove a unit in progress.

Save `05-unit-removed.png` showing the finished day two unit absent with the download size or restore action.

## 6. Fetch it again

On unmetered Wi-Fi, make a fresh request for the removed unit. Wait for verification. Confirm the same release, completion history and restored media. Record the elapsed time and any unexpected state.

Save `06-unit-restored.png` showing day two available again after the new download.

## Close the run

Record the outcome for every step and any missing observation. Keep the six private captures associated with one run. An interrupted or failed run needs a factual note and the step that failed. Do not substitute a verbal report, a simulated screen or a screenshot from another release. Leave P43.23 pending-live until the integration owner reviews the observations and names all six actual artifacts in the authorized ledger. A complete set of filenames alone cannot establish a pass.
