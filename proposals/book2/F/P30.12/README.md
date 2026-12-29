# P30.12 · Spoken decisions (draft)

Run `bash proposals/book2/F/P30.12/check.sh` at the reference root with JDK 21 and
LIB as for P30.06. For a sliced checkout set SURFACES_ROOT to the reference tree
containing DecisionSheet.kt and HeavyChoice.kt under surfaces. Both are compiled unchanged.

Mount one SceneChoice only for a revealed, scene-routed interaction. Use the card's
DecisionPrompt and visible DecisionRows in their original order. Pass the same
session-checked choice callback as the sheet. The callback must compare the retained
occurrence before dispatch. Zero is a valid handle. There is no skip or cue action here.

Draw the prompt as a beat, then expanding full-width rows with 48 dp minimum targets.
The style distinguishes paired straight or curly double quotes from actions without
changing the label. Draw the director's already-revealed outcome in place, using the
phone's spoken-line renderer for speech. Only that host sees the speaker and lexicon.
After a wrong answer call retry with the matching projected attempts after the last beat.
On host rejection rebind from the authoritative view.

Use begin, progress and tick with monotonic milliseconds for holds, cancel on release
or interruption, and dispose on replacement. Use secondTap for accessibility or
reduced motion and show a separate confirm action beside the selected row.

The synthetic JVM tests compare opaque selection sequences with the actual sheet and
exercise its retry and hold policies. They do not prove VM world equality. Chapter cases,
Compose rendering, SceneChoiceShots for prompt and outcome, Gradle and device proof remain open.
