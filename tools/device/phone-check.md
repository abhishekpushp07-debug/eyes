# Eyes phone check

Use a spare physical ARM Android phone with a trusted computer. The owner can check the library and the launcher shortcut without connecting the phone to a computer. The two automated checks below run only on a dedicated debug install. Neither one measures release performance.

## On the phone

1. Open the separately installed **EyesCheck** app. Confirm that the library appears. Leave the Mini game unopened for the first robot run.
2. Go Home, press and hold the **EyesCheck** icon and tap **Studio gallery**. Record whether that shortcut opened the gallery. Entering the gallery by another route cannot confirm the shortcut.
3. For the owner's verdict, use a build that actually offers both **Default** and the approved title profile. Switch between them and describe in one sentence whether it feels like a real phone. A Mini-only installation cannot answer that question.

## For the tester

Use the reviewed joined revision and a fresh test installation. Record its revision, APK hash and Android version privately. This command selects only the Mini fixture and keeps the debug package separate from the player's install.

```sh
./gradlew :app:assembleDebug -Pstudio.titles=mini -Pstudio.applicationId=studio.app.phonecheck -Pstudio.appName=EyesCheck
```

Verify the package ID and signing identity through the normal private build process. Use one unlocked spare phone, a USB data cable and current Android SDK Platform Tools. Enable USB debugging only on the test phone. Approve only your trusted computer.

Before any manual install, check the target locally. Never paste the device list or identifiers into a report.

1. Run `adb devices -l`. Require one authorized USB phone. Check its serial against the intended phone, `adb -d get-serialno` and any nonempty `ANDROID_SERIAL`. Stop on any mismatch. Use its numeric `transport_id` as `T` below.
2. Run `adb -t T shell am get-current-user`. Use that numeric Android user as `U`. Confirm the test profile is active. Check `adb -t T shell dumpsys package studio.app.phonecheck` privately. If installed on any profile, stop and check the origin and test state. Do not replace or clear it.
3. Substitute the verified numbers for `T` and `U`. Recheck the same foreground user immediately before installing. If the phone reconnects or the user changes, stop and verify again. Use the verified APK on the fresh test installation.

```sh
adb -t T install --user U app/build/outputs/apk/debug/app-debug.apk
python3 tools/device/phone_ready.py
python3 tools/device/phone_ready.py --guide
```

The helper pins the USB transport and foreground Android user per invocation. The launcher check, stop and start explicitly target that user. Keep the same phone and user throughout. A detected switch stops the check.

Use Python 3.9 or later. On Windows use `py -3` in place of `python3`. The first Python command only checks the connection and package. The guide lets you choose one test. Keep the phone unlocked, awake and untouched during a test. Disconnect and turn off USB debugging afterwards.

| Choice | What happens | Evidence to retain privately |
| --- | --- | --- |
| 1 or `--starts` | Force-stop and reopen the dedicated app ten times. Check fresh process logs for StrictMode and crashes. | P13.03 result and the ten debug TotalTime values. Confirm the successful install and visible library separately for P01.06 and P13.01. |
| 2 or `--robot` | Force-stop the dedicated app and auto-play Mini, updating its test save. Use a fresh Mini state. | P13.13 requires an ordered title-ready and episode-ended pair in one process. Repeated snapshots must retain the same ready event. The helper checks the printed hash format and positive revealed count. |

A STOP message means the evidence is incomplete. Unsupported launch reports, device timestamps or log formats can also cause a stop. Do not count the preflight as a test. Keep serials, logs, screenshots and app data private. The helper does not install, uninstall, clear data, reset logs or change device settings.

## Remaining evidence

- P10.06 uses AndroidFileSpaceTest on hardware. P10.18 requires a confirmed backup on a disposable test installation and verification of the same save after restore. Never experiment on a player's data.
- P10.25 uses `kill-test.sh` on its own test package and requires twenty recoveries plus the visual return to the correct chat position.
- P12.19 and P12.25 require the shortcut and the owner's own verdict described above.
- P13.25 uses `cold-start.sh` on the dedicated benchmark device for ten library and ten Mini runs. The debug launch numbers cannot replace those medians.

E owns the aggregate device run and acceptance record. Do not repeat verified runs for the same evidence.
