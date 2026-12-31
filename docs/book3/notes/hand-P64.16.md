P64.16 | **06078843a** | **HAND-IN**, its two mends want a stranger (S08)
ran on 06078843a: `:app` whole 466, 0 failed, 4 skipped (its last run was before a comment in one test and two lines of docs) · `:apps:calls` 143, `:ui:phone` 709, `:engine` 1,869 with apiCheck, `:sim` 399 (1 skipped), 0 failed · checkPurity, checkGenericity, mountCheck, ktlintCheck green
checks: CallToneTest 6, CallSoundTest 8 (one new), in `:apps:calls` 143 of 143; `:app` RealCallWalkTest, CallVoiceTest, CallVoiceRoadsTest green (14 ran with P64RingTest, its 3 red); device check pending-device
mended, red first (c76e2aace, the lead): an app ended on hold rang on with 3,648 ms. A new session stands on Untimed until it has read his setting, and under it five seconds were worth nothing (`TimePolicy.kt` atLeast). RealCallTest.fiveSecondsAreThereAlsoBeforeThePhoneKnowsHisSetting, P64RingTest.aRingLeavesHimFiveSeconds
breaks by the stranger B2: 15 of 15 noticed: sound1 5, the ring during a real call 1, app1 4 (also the hold that is not kept when the app is ended, noticed since the mend), app2 3, app3 2 (no "on hold" in the room, the story not paused)
mended here, f2431b5e4: our ring went on sounding and shaking while somebody really called. Somebody else must break this.
who calls it: rememberCallSound in `CallsPlugin.Call`; CallVoice `P64Wiring.kt:22`, RealCall `P64Wiring.kt:30` | finds nothing: no call, no sound; a silent phone stays silent | 360 x 568: no words of its own
did not run: `tones.py --check`, detekt of the modules (changed files 0), a phone
