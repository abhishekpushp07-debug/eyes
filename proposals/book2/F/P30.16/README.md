# P30.16 · In-hand tool surfaces draft

Run `bash proposals/book2/F/P30.16/check.sh` at the reference root with JDK 21,
LIB and SERIAL as in P30.06. Include the cached coroutines JVM jar in LIB.
The isolated JVM check runs the synchronous SurfaceLayer, PhoneReducer, PhoneUiState,
SurfaceHost, QuestionBar, SceneUi and the P30.06–07 drafts. It omits Compose annotations,
the plugin lookup and the asynchronous factory. Test lists copy on write. Any attempt
to start a Compose observer fails the check.

Retain one SceneSurfaces per visit. Supply the shell's actual immutable state and
synchronous UI dispatch. On presentation, associate the accepted overlay owner with
its request, SurfaceLayer, localized prompt and glyph. Project on each new director
frame, shell change, cover or replacement. Keep that frame for redraws. A null
projection exposes no tool or input. Rebind hurry only on an eligible frame.

Draw the frame's place under its expanded tool and the question in the existing
QuestionBar slot. Bind the renderer to the frame as SurfaceHost. Capture that frame
at gesture start for pin, travel and openPin too. The shell still owns submission,
dismissal, validation and the checked tray host. Never retarget a delayed callback
to a new frame. A mode switch, lock or owner change revokes old gestures.

Minimize through pin(true), wait for the pinned projection, then travel. LeaveScene
and EnterScene here affect only the shell route so the existing reducer permits app
navigation. Retain the director visit, revealed beats and overlay throughout. On
return use pin(false) at the place. No action advances the director or emits a cue.

The checks use synthetic requests, routes and revealed beats. The original episode,
away compiler integration, live shell dispatch and observer lifetime, Android search
and tray rendering, Gradle and device checks remain open.
