# Choice deadline validation

From the checkout root, set LIB to the absolute directory with Kotlin 2.5.0 embeddable compiler and runtime, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21 and run `bash proposals/book2/F/P29.10/check.sh`. The JVM check extracts the model declarations without serialization or the unrelated claim target.

## Binding fields

For a same-day close use `deadline = "06:00"`, optional `seconds = 7` to fix the real wait and `onTimeout = "Exit"`. For a real-time fuse use a positive integer such as `deadline = 7` and omit seconds. Supply a unique case-sensitive label prefix. A wrong option requires `allowWrongTimeout = true`. Retry questions reject deadlines.

For `onTimeout = "none"` validate each reachable incoming flag set separately. Pass the complete lowered program, absolute ask index, interaction table, current story instant and the next timed main-line instant if any. The walk keeps pre-existing flags, skips waits and context changes, follows forward jumps and requires an executable continuation. Null means no option. Index zero selects the first option.

This draft accepts decoded fields. Source parsing, enumeration of incoming states, pack output, legacy marker migration and chapter verification remain open.

## Resolved source clocks

Call `DeadlineBinding.bindResolved` after lowering with the original episode, successful
`TimeResolver` map, the same event classifier, the resolved operations and parallel source refs,
the interaction table and a reachable incoming flag set. The source of an Enter can also identify
an Ask. Exactly one Ask must match. The choice inherits its resolved instant. Only the first
later authored main-line clock sets the upper bound, including a classified missed call.
Archive dates, untimed rows and conditional clocks do not shorten that window.
The action window's `InteractionDef.closesAt` is an operation position, never a clock.

The focused test also compiles the pinned AST, EpisodeClock and classifier overload of
TimeResolver with EventDef and EventKinds. Synthetic input supplies the classifier and lowered
operations. The full lowerer, default event grammar and pack output are outside this check.

To reproduce the no-selection edge, place a conditional jump at index 2 with flag A
already set and a lock at index 3 in a four-operation program. A target of 4 faults
in the VM even on fallthrough. Expect BIND_TIMEOUT_NO_PATH. Target 3 is valid.

A reachable next question must reference an existing interaction. To reproduce, use one interaction,
pass with no flags, and branch through a wait to Ask(1). The VM would fault on that missing entry.
The check now expects BIND_TIMEOUT_NO_PATH and also covers the other arm and an existing next question.

Pass ContinuationState with the lowered page count, completed page keys and existing attempt keys
from the same reachable snapshot as priorFlags. The default assumes no pages or existing attempts.
To reproduce, use a single page and follow a pass with Page(1) and a lock. The missing page faults
before the lock. Page(0) can open, but when already completed it cannot rescue a trailing wait.
An already attempted Ask also falls through after the interaction index check.

To reproduce a false continuation, pass from Ask(0) to an optional Ask(1) and then Page(0)
with an empty page table. The optional question does not block execution. Expect
BIND_TIMEOUT_NO_PATH. Replace the page with an ending lock for the passing control.
A repeated Ask(0) or a non-ending lock at the end of the program is also insufficient.
See docs/bindings.md for the required state and scope of this structural check.

To reproduce a stale binding, keep the Ask and its source position fixed. Mark the third
option wrong in the parsed choice but leave the old successful result in the lowered table.
The resolved binder rejects the mismatch with BIND_DEADLINE_INVALID before selecting a timeout.
The unchanged choice still selects index 2. Supply the same compilation snapshot throughout.
Matching prompts, ordered labels and results alone cannot prove snapshot identity.
