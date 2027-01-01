# P26.02 · Checkout-local producer switch

Enrol the task instances and exact leaf case IDs before the first input read. Call
`beforeRead` once per task and abort on rejection. Forward each leaf result once.
A failed, unexpected or duplicate case retires the entire build. The trusted verifier calls
drained once per actual task with every parsed report leaf after draining its events.
Use the same exact class and parameter identity for inventory, callbacks and reports.
Pass false for every non-pass, including skips. Never collapse duplicate leaves.
The caller must read fresh reports belonging to that task and cancel on parse failure.
On build failure or missing events call cancel. Route every checkout change through
edit and call close on supervisor shutdown. Keep local effects bounded and synchronous.
Do not wait on another process while holding the owner.

The last successful callback selects the invocation inside the same lock as retirement.
Consumption rechecks selection and retires it before applying one local effect.
This JVM component does not authenticate the verifier or detect an unreported edit.
Gradle wiring, persistent publication and the two-book build remain open.

Supply the local parser to `consume`. Under the checkout lock it reads the books
and rows once, validates eligibility and passes a detached row list to the effect.
The in-memory union checks prerequisites and proof names only. The gate must still
verify module reports and a reviewer must inspect evidence. See `docs/gate.md`.

## Reproduce with existing compiler and JUnit jars

```bash
set -eu
src=proposals/book2/H/P26.02/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore DiscoveryTest ProducerSwitchTest LedgerEligibilityTest GradleReportsTest TaskReportsTest ProducerBindingTest LivePlanTest TestEventsTest CheckoutBuildTest BookInputsTest
```

Use TaskReports for default Gradle XML. Supply a private build scratch parent.
Pass each suite directly from the task serializer to writeReport. Keep binary
results elsewhere. Pass the same leaf descriptor instance to beforeTest
and afterTest. Forward class and name at start and success at finish. Preserve callback order.
After all callbacks and writes close call finish with the actual task outcome.
Call complete once with overall build success or failure. Close on interruption
and remove scratch after writers stop.
Abort on false, null or exception. This assumes trusted writers, stable file
keys, no external modification and bounded reports. It rejects unexpected
entries, directory substitution with a different key and symbolic links.
Keep each task’s XML files in place until completion. On a filesystem with
hard links, TaskReportsTest.oneXmlFileCannotProveTwoProducers links one report
into two task directories. The second drain must reject the unbound link before checking file keys
and retire the build. Independent writes of identical bytes still count.
After finish, retain the directory, filenames, file keys and bytes through consumption.
TaskReports rechecks these before reading inputs and before applying the effect.
To reproduce, finish two tasks with identical results and swap their report files.
The ledger read must never start. An in-place overwrite during the read must abort
before the effect. See TaskReportsTest.finishedReportsMustSurviveUntilLedgerRead
and lateCopyDuringReadCannotReachEffect. These checks detect persistent changes
between observations. Writer binding rejects unregistered files at the first
drain. It cannot detect replay through a trusted serializer or transient edits between scans.
Gradle registration and device evidence remain open.

TaskReports admits a leaf under the checkout lock before recording its descriptor.
An edit, cancellation, unknown case or second start for the same task and case
rejects the callback immediately. The checkout can still change after admission,
so completion and consumption must also pass the existing checks.

Pass the module and all declared test classes from each parsed definition.
A credited row must resolve each declared test to one module and fully
qualified class among the drained producers. Qualify duplicate short names.
Variants of one module may share a class. For repository checks a class
provided by multiple modules is ambiguous. Use absolute Gradle task paths
and reportId for every leaf. The caller still owns full inventory discovery.

Read the private pending-live checklist inside the same readInputs callback
and supply its text as Inputs.livePlan. Use one plain section per pending
row with a heading such as `## P26.11 — Counter` followed by instructions.
Use plain paragraphs or numbered lists without markup blocks or subheadings. Avoid
less-than signs and lines starting with a square bracket.
Additional future sections are allowed. The check only matches section IDs
and requires body text. Reviewers still verify visible steps and proof criteria.
No checklist or proof is published by this code.

For typed listeners use TestEvents with a list of task instances paired with
their inventory of (class name, XML case name) pairs. Bind Task::getPath,
TestDescriptor::getClassName and TestDescriptor::getName when the runner
uses that exact name in XML. Keep parameter suffixes. Forward atomic leaves
only to before and after using the same task and descriptor instances.
Only a successful leaf may pass true. Reject runners whose names cannot be
matched exactly. A changed name, path or failing accessor cancels the run.
The JVM tests use synthetic descriptors. Real Gradle listeners remain pending.

Use Definition.producers to bind a test to the nonempty set of exact Gradle task
paths required by the build. All must report that class unambiguously within one module, even for repo checks. Without
a binding, variants may repeat a unique module and class as before. The build
must supply the variant inventory independently of the reports.

Keep registered task instances and their path accessors available through the
terminal callback. TestEvents checks their original paths again before reading
inputs and immediately before applying the result. A late change or failed
accessor retires that invocation. These observations require the same checkout
owner throughout. They cannot detect an external edit that was already undone.

For cooperating JVM supervisors call CheckoutBuild.run with one stable private
directory per checkout on a local filesystem that supports exclusive locks.
Use a single shared supervisor class loader per JVM. Never replace, alias,
open separately or delete producer.lock. A busy checkout returns false without
invoking the callback. True means only that the callback ran to completion.
Check TestEvents.complete separately. Use the supplied owner and scratch for
the entire build, including edits and synchronous consumption. Join all writers
before returning. A failed process leaves its directory behind. A new run
never reads it. Remove abandoned scratch only after all writers have stopped.
The test uses a separate local JVM to check contention and abrupt process loss.
This does not recover partial external writes or fence independent orphan writers.

For a build use
`events.completeBooks(success, docs, { JsonSlurper().parse(it.toFile(), "UTF-8") }, ::applyRows)`.
Before the first task starts, pass a plan to the TestEvents constructor.
For example, set `key = TestEvents.Requirement(id, module, test)` and pass
`listOf(key to listOf(debugTask), key to listOf(releaseTask))`. Pass contributions
directly from variant registration in a list. A map keyed by requirement would
discard earlier variants. Each contribution must contain at least one task.
All variants must prove the same class even when their contributions arrive separately.
Use the original task instances, independently of XML. The constructor snapshots
each requirement before reserving the checkout. Later changes to caller-owned
lists cannot add or remove a producer. Keep duplicates visible. A new task
with the same path cannot supply the original task's evidence. A repeated task
in one requirement aborts consumption. For decoded inputs passed to complete, supply the same task paths on each
credited definition as in the registered plan. Omitting a binding used to
allow a fallback to class-name matching. Run
TestEventsTest.directInputsCannotReplaceTheRegisteredProducerPlan to compare
an omitted binding with the exact enrolled task. Without a plan, complete
still requires trusted inputs that already bind producer identity.
The adapter reads every book index, the CSV and
any required LIVE plan under the owner. Declare those inputs in the Gradle task.
The index parser is injected. A reviewer must inspect named artefacts.
The adapter reads UTF-8 CSV directly, including quoted notes, doubled quotes and embedded
line breaks. The 627-row test uses synthetic definitions and a real temporary
CSV and XML report. Actual Gradle registration and index parsing remain open.

For every pocket claiming credit, the index must also retain each planned test
and its module. To reproduce, run TestEventsTest.creditedPocketCannotDropAPlannedSuiteFromTheIndex.
Register a test and finish its XML, then supply an empty test list for that pocket.
The build refuses the missing requirement before invoking the local effect.
Uncredited pockets can still have future tasks in the plan.

## Discover the inventory before filtering

For a JUnit 4 worker, give each task the result of
`discoveredCases(request.runner.description, Description::getChildren, Description::getClassName, Description::getMethodName)`
before applying any filter. Use the same class and method accessors on callbacks.
The input must be the full static tree for that task. An already filtered discovery
cannot prove coverage. Dynamic tests require a different source of truth.
Keep distinct leaves even when their labels match so registration can reject duplicates.

Run DiscoveryTest with the command above. Attach the test-source JUnitProducer
before running the request. It retires the invocation on failure, assumption or
ignore even when JUnit reports overall success. Only the full two-case request
earns credit. The filtered subset and assumption both have matching synthetic
XML for finished callbacks. Neither can earn credit. Gradle task discovery,
listener registration and the Gradle XML writer remain open.

## Run the local JUnit 4 worker

Use the command above to run DiscoveryTest. Its two local producers each run the five
LivePlanTest cases plus two parameter labels containing XML punctuation. For each
task, runJUnitTask writes suite XML into its own scratch directory from the completed
JUnit callbacks. The pre-registered inventory and producer plan must match both runs
before one local effect can fire. Ignored, assumed and partial requests are rejected.
This is a host runner for a trusted static request. It cannot replace Gradle's writer
or prove that a Gradle variant was selected.

Run BookInputsTest.missingPlanCannotMaskAnInvalidLiveClaimAfterTaskCompletion.
With no pending-live.md the final check first identifies a DOC-only pocket
claiming pending-live. With only valid claims it names the missing LIVE
sections instead. Always run eligibility and validateLivePlan together,
as ProducerSwitch.consume does. Other I/O errors still abort the read.

In DiscoveryTest the two real JUnit requests each include a tab and a space in
otherwise identical parameter labels. XML must preserve both case IDs. The
worker writes these attributes through the JDK serializer to avoid whitespace
normalization. The existing ignored and assumed cases must still refuse credit.

The same DiscoveryTest now keeps the first checkout's reports on disk while
rerunning just one of the two registered variants in a fresh build directory.
Even with a successful terminal signal and nine fresh leaves, the partial build
must read zero indexes and deliver zero effects. The full build reads two
synthetic indexes through the supplied parser stub and delivers both rows once.

Run TestEventsTest.rejectMisboundDiscoveryBeforeOpeningCheckout with the command above.
Registration now checks every contributed task against the unfiltered class inventory
before reserving the checkout. A wrong module, missing suite, divergent package or
ambiguous short name fails even before the first producer starts. Qualify class names
when needed. Registration only checks the supplied plan. The fresh closed reports
and the two indexes must still pass the same producer check at consumption.

Run DiscoveryTest.missingOrReplacedTaskStopsBeforeAnyDiscovery from the suite above.
Supply the scheduled test objects and the independent producer plan to enrollTests.
It snapshots both the requirement list and each producer list before querying a runner.
DiscoveryTest.discoveryCannotDropARequiredVariantBeforeRegistration clears both during
discovery and checks that the missing suite on the second task still blocks registration. A missing second task or an equal replacement prevents
both JUnit trees from being queried. Reversing the two original tasks preserves their
graph order. This checks the adapter boundary only. Gradle task graph wiring is open.
Repeated producers across rows of one requirement also fail before any discovery.

Run DiscoveryTest.discoveryCannotMoveAnotherProducerEvenIfItsRunnerWouldRestoreIt.
The first runner changes either its own path or the next variant's path. Both must
abort before the second runner can restore the original name. A later runner renaming
an earlier task must also fail at registration. Paths are sampled
before discovery, around each runner and again before opening the checkout.
The graph owner must still serialize edits within a runner call.

Run DiscoveryTest.localWriterMustRecognizeItsOwnOutputBeforeFirstDrain.
The local JUnit producer uses writeReport for every suite. Each new output
is created exclusively, its file key recorded at creation and its bytes hashed
as they leave the serializer. At finish, compare the entire directory to these
records before parsing. Appending whitespace to a passing report or replacing
it with an identical file between writing and finish must reject the run.
Deleting and recreating the file with the same bytes must also fail. The local
runner holds one read handle per report until complete or close to prevent
file key reuse. Bound the suite count to available descriptors and always close
the listener. Use private scratch and serialize access during each write and scan.
Run TaskReportsTest.copiedReportWithMatchingCallbacksHasNoWriter. Copy a
successful suite into a second task's empty output directory with matching
callbacks. Even a distinct file must fail before reading ledger inputs. Two
independent writers may emit identical bytes. A directory-only Gradle report
cannot earn credit. A trusted adapter must bind each invocation to its own
writer at emission, including hub and solo builds sharing a task path. Never
replay previously saved XML through writeReport. The adapter and production
registration remain open.

Maintain one plain section per LIVE pocket in `docs/book2/pending-live.md` across
the full book indexes, including future entries, completed entries and entries
awaiting a device. Use a heading like `## P26.01 — Check` with the actual pocket ID,
then give the owner steps and the required number or screenshot. The structural
check verifies section coverage. Reviewers must still verify the instructions
and inspect the actual evidence. A plan grants no credit on its own.

Reproduce with `BookInputsTest.liveInstructionsFollowDefinitionsEvenWithoutPendingLiveRows`.
Omit the plan for a mixed DEV and LIVE definition with no row, then with a
pending-device row and a completed row. Each must reject before the effect.
A fresh invocation with the plan must succeed. Recompile all internal callers.

Run `BookInputsTest.guideMentionsAndLookalikeHeadingsCannotCompleteThePlan`
to check the proposed heading convention. In a twelve-section synthetic plan,
replace the first em dash with a middle dot. The gate must report the first
ID and apply no effect. Restore the dash and omit the other eleven sections.
Even an explicit reference to a second ID in the guide leaves all eleven
missing. The complete control applies one local effect. This checks structure
only and supplies no owner evidence.

For local JUnit 4 tasks sharing a complete suite, use JUnitTasks.classTasks
with the selected classes and an independent expectedCases list per task.
Recompile callers. A fresh parameter provider can still omit a case.
Run DiscoveryTest.sharedClassesCannotSilentlyDropAnExpectedParameter.
One variant expects three parameters but receives two. Changing its roster
during path lookup must not erase the mismatch or produce reports.
The class factory creates a new request per task after graph
checks. A retained runner filtered before discovery can otherwise omit a
parameter on both sides of the identity check. Reproduce with
DiscoveryTest.sharedClassSelectionStartsFreshAfterAPartialRun. Filter a
two-case request to one leaf, then use the class selection and verify both
case names in the new report. The two-task checkout test checks each report
has all four or five expected cases, even on the missing-task control.

For custom runners, enrol each unfiltered request with JUnitTasks and pass
expectedCases from an independent full selection for each task object.
Preserve each class, method, parameter label and occurrence count. Discovery
order may differ. Never build this roster from the runner being checked.
Run DiscoveryTest.oppositeFiltersCannotPoolCasesAcrossVariants. Give hub
only case 1 and solo only case 2, then shorten the input during lookup.
The union looks complete but enrolment must fail before any task starts.
This checks agreement with supplied rosters. It cannot establish their origin.
Call run with the registered task object only. The batch holds the exact
runner used for discovery. Two tasks cannot share a runner in that batch.
Run DiscoveryTest.executionUsesTheExactRunnerDiscoveredForThisInvocation.
Switch the request between hub and solo after discovery while keeping the
task path and leaf names identical. Only the enrolled body may run each time.
The supervisor still has to select the right variant and supply fresh runners
at enrolment. This fixture does not verify Gradle variant selection.

At first enrolment, pass the supervisor's independent list of selected task
objects and fresh runners as expected. Recompile all callers. Never derive
that list from the lookup under test. The batch snapshots it before callbacks
and compares both identities before discovering each request. Reproduce with
DiscoveryTest.staleHubCannotEnrollAsSoloAtTheSamePath. Select solo only,
return a retained hub runner with identical path and test names, then try
the current runner. Only the current runner may start. Supplying a stale
runner on both sides remains a supervisor error outside this local check.

In TestEventsTest.finalPathLookupCannotChangeTheCreditedReport, the last
producer lookup returns the same path but appends a space to the passing XML
after input loading. Run TestEventsTest with the command above. The producer
check must finish before the final report comparison. Expect rejection, zero
effects and no retry. The supervisor still needs exclusive control of scratch
and stable accessors. This does not cover concurrent external writers.
