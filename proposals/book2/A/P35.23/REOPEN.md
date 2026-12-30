# P35.23 · Reopen an identical recap

Open the same page while its mount is being read, or while its saved list is being copied.
The older callback must leave the newly published recap alone. Complete the older speech, try its
button, then press the new Continue twice. Only the first new press may advance.

## Reproduce on the JVM

Run Bash from this proposal directory in the candidate checkout. Use a local Git repository
containing all three commits. Set LIB to an absolute directory with the cached jars below.
The temporary BASE must keep the original A sources. The runner reads the candidate from beside
this file. No network, Android SDK or private helpers are needed.

- OpenJDK 21, JVM target 17
- Kotlin compiler embeddable, stdlib, test and test-junit 2.5.0
- Kotlin reflect 1.6.10, kotlinx-coroutines-core-jvm 1.11.0, annotations 13.0
- JUnit 4.13.2 and hamcrest-core 1.3

```bash
set -euo pipefail
: "${LIB:?Set LIB to an absolute jar directory}"
T=5318a2bce38e7d2a08aaed51390d89613e977155
A=fa5e6ff8bbdd25a686800b3d5207dfea63007a1a
F=4f443c0b0a3240db795e170337df92ff4b904b25
repo=$(git rev-parse --show-toplevel)
RUN=$(mktemp -d)
BASE="$RUN/base"
export BASE LIB RUN
mkdir "$BASE"
layer() {
    git -C "$repo" archive "$@" | tar -x -C "$BASE"
}
phone=ui/phone/src/main/kotlin/studio/ui/phone
layer "$T" apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt \
    engine/src/main/kotlin/studio/engine/{query/InteractionView,vm/Input}.kt \
    kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$phone"/{notify/NotificationCenter,scene/SceneProjection}.kt \
    "$phone"/shell/{PhoneReducer,PhoneUiState,QuestionBar,ResumeAccess,SessionNavigation,ShellLayers,ShellRestore}.kt
layer "$A" proposals/book2/A/P35.{05,15}/src/main \
    proposals/book2/A/P35.23/{page-check.sh,deadline,src/main,selection/src/main}
layer "$F" proposals/book2/F/P29.{07,11,12,24}/src/main \
    proposals/book2/F/P29.24/{check,return-check/ShellFixture.kt} \
    proposals/book2/F/P30.02/script/model/src/main \
    proposals/book2/F/P30.{06,07,09,10,11}/ui/phone/src/main

red=0
report=$(CONTROL=1 bash reopen-check.sh) || red=$?
printf '%s\n' "$report"
test "$red" -eq 1
grep -Eq '^Tests run: 13, +Failures: 2$' <<< "$report"
grep -Fq 'reopeningInsideMountReadCannotCancelTheNewPagesContinue(' <<< "$report"
grep -Fq 'reopeningWhileCopyingThePageKeepsOnlyTheNewSpeechOwner(' <<< "$report"
CONTROL=0 bash reopen-check.sh
```

The control must compile and report exactly 2 failures in 13 tests, both in PageReturnsTest.
They are reopeningInsideMountReadCannotCancelTheNewPagesContinue and
reopeningWhileCopyingThePageKeepsOnlyTheNewSpeechOwner. A compilation error invalidates the run.
The candidate must pass all 13 tests. Ten cases are retained. Three are new, including a control
that queues identical requests under lock, unlocks, checks expired offers and tests immediate Back.

The runner uses the pinned shell reducer, SessionNavigation and F return path, with JVM state and
lifecycle substitutes and reduced notice, VM and place declarations. Bind once after a committed
ordinary page selection. A deferred destination requires a fresh selection. Real TalkBack cancellation,
focus after Back, Android lifecycle integration, timed resume and the mini day-two gate remain open.
