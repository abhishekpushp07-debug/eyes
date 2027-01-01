# P49.22 · A distinct rehearsal build

From the checkpoint root run `bash K/P49.22/run.sh lib build-rehearsal refs`.
In a checkout use `proposals/book2/K` in place of `K`. Point the last argument at
technical reference 5318a2bce38e7d2a08aaed51390d89613e977155. The three patch paths
name the required originals. Use Bash, sed, GNU patch, JDK 17+, existing Kotlin 2.5.0
and JUnit 4.13.2 jars with supporting jars and a fresh output directory.
The runner applies the diffs only to private copies. It compiles the hub policy
alongside JumpLink and RehearsalStrip with explicit API and standard library only,
then runs forty-six isolated JVM checks. The fixture filesystem must support
symbolic links and atomic moves within a directory. Two checks need Bash
with `ulimit -f` and the XFSZ signal.
Keep P49.04, P49.05, P49.06 and P49.10 beside this pocket. The runner compiles Play.kt
and RouteFinder.kt first so that Jump.kt has its own class output directory.

For just the two variant checks use `bash K/P49.22/run.sh lib build-variants refs variants`.
The app chooses the solo host whenever the studio.solo property is present,
including an empty string or the literal false. That host omits :ui:hub.
Only register the app rehearsal build type and its generated source directory
when the hub dependency is present. Otherwise the app would offer a rehearsal
without the module that supplies its local policy and banner. The standalone
staging task remains declared. No solo variant consumes its output.

The focused checks compile the patched app script's host choice, audition
settings, variant registration and dependency statements against a Kotlin
recorder. They check the three solo values and the absent property, each with
audition on and off. The hub keeps its own rehearsal suffix and name in both
cases. The recorder assumes the reference plugin's debug, release and benchmark
build types. It cannot establish Gradle task registration, variant matching,
actual application IDs or banner display.

The hub uses P49.10 from debug. The app uses P49.06 from its opt-in dev tree.
Each patch stages one named file under its own module's build directory.
Only rehearsal adds the staged directory. Ordinary debug retains P49.10
and the dedicated policy stays in rehearsal. Keep unrelated tools out.

The staging task tracks a file collection without skipping empty sources.
A required single input can fail validation before cleanup. Each task requests
a fresh check even with unchanged inputs because the compiler sees the whole
generated directory. The action verifies the destination against the configured
build root and rejects a redirected path or a directory at the file name.
Only then may it remove its own old file. Each action resolves the named
input under the canonical project directory. A missing input, a link that
redirects the input or a source ancestor, or an unexpected output neighbor
stops staging. Restore the named input and inspect any unexpected
files before rebuilding. Use a private build directory with one writer.

Copy to a unique `.part` file in that directory. Close it before moving it
atomically to the Kotlin name. If the copy or move throws, remove the
temporary file and fail the task. The old staged file is already gone.
Never fall back to a direct copy. If the writer dies before cleanup, staging
stops on any unexpected file. Before retrying, confirm the writer for that
directory has stopped. Inspect the exact path and bytes against the source
from the interrupted build. Even a byte-for-byte match with the current
source does not authorize promotion or establish who wrote the file.
If ownership is uncertain, stop. Move only the confirmed file to a new,
private location outside generated sources. Use a move that refuses to
overwrite, such as `Files.move(part, destination)` without options. Leave
the other module and unrelated files alone. If another entry still blocks
staging, inspect it separately. Never sweep a directory or a filename pattern.

The runner checks the patched declarations, extracts both Kotlin file actions
and executes them in fresh, isolated fixtures. Both actions run again with
unchanged inputs and reject added Kotlin files at the top level and one level
down. The fixtures also cover missing input, empty directories in place of
files, output redirected to the source directory, a different source reached
through a file or directory link, and recovery without cleaning. Fixtures
place each build directory directly under the module root.

Two staging tests run disposable child JVMs. The runner copies the
extracted actions and inserts a halt immediately before each atomic move,
after the output stream closes. Each child exits with status 73 and leaves
one complete temporary file in place of the previous staged source.
Ordinary, unmodified actions must refuse to promote it both when it matches
the input exactly and after an equal-length edit. A move to an occupied
inspection path must fail. Moving only the inspected file aside leaves a
second byte-identical file blocking staging. Its owner moves that file
separately. Only then may the current source stage. The other module's
staged source must survive throughout.

The direct JVM compile uses the original files. Eleven recovery tests use
private copies. Each records the source of every class in a clean compile,
then adds a temporary annotation to JumpLink and RehearsalStrip to change
their class bytes. Both files also gain a temporary class with a nested class.

One test breaks and repairs each file separately. Two edit both files at
once with a syntax error in one. Two switch the error to the other
file on the next edit, in both orders, without a successful build in between.
Two remove the broken input between two bad edits of that same file.
Two more interrupt a copy at the same point. A child JVM with a small
file-size limit first proves that a direct copy leaves a nonempty prefix.
Running the patched action on the same padded input must fail with the
same I/O error, leave the input intact and leave the output directory
empty. The limit applies only to the child.

The final two cases model the disk state after a writer dies mid-copy.
Each seeds a known prefix at a unique temporary path. Two ordinary retries
must refuse it and preserve its bytes. The fixture tries an occupied
destination, then explicitly moves the inspected file aside. A separate
writer keeps a temporary file open in the peer directory across both retries
and the move. It writes another byte before closing and setting its own file
aside. These checks model the interruption and do not kill a process or
coordinate concurrent writers to the same directory.

In each case remove the old copy and leave the valid peer alone. Check its input and staged
bytes through both failures, the staging rejection and the final repair.
Submit only the broken file on the second failure, even though both must
still compile.
Each compiler failure must name only the current broken file, emit no classes and
leave the untouched classes unchanged. Submit only the last repaired file
on the final retry. With the same cache, a failed pair must still compile
both files in one incremental iteration. Check each iteration for duplicate
outputs after the compiler returns. The emitted paths and source owners
must match the clean compile. Every final class must match the direct
compile byte for byte and all temporary classes must disappear.
A failed build can leave class files on disk. Require a successful build
before using any of its outputs.

This fixture uses the Kotlin 2.5.0 incremental JVM compiler in one module
with an unchanged classpath and explicit lists of edited files. It does
not exercise Gradle's change detection or Android task graph.
Verify actual Gradle dependencies, task reuse, source inclusion and incremental
behavior before integration. In particular, add a second Kotlin file to the
generated directory between otherwise identical rehearsal builds and require
the next build to stop before compilation.

The proposal adds a rehearsal build type with its own suffix, name and platform
edit icon. It disables backup and removes permission declarations. Keep the hub
policy in rehearsal sources only. Bind the banner above every hub view. Use a
positive episode count from a checked title and the director's own skippable flag.
For this variant bind both consent purposes and all outbound requests to the
local policy only. Construct no service adapters or queues. The policy has no
transport or storage ports. Keep JumpLink explicit to the launcher. Add no public
filter. Use local app-private storage belonging to the suffixed application ID.

The release audit patch checks merged XML, original class names and qualified
member owners in the R8 mapping and DEX markers in both the APK and the app bundle.
A method inlined into an ordinary class can retain its original owner only
on an indented member line. Check the owner before the method name, ignoring
comments and unqualified members. This assumes standard space-separated mapping
rows and cannot recover origins omitted from the mapping. Require a nonempty
primary DEX and manifest in the APK root and in the bundle's base module. Check
every DEX entry, including secondary files in additional modules. The packaged
manifests are checked only for presence and size. Resolve short and dot-prefixed component
names against the explicit merged manifest package. Reserve the complete
package segment `rehearsal` (case insensitive) for the variant in the app ID,
component names, original class names and DEX descriptors. A component such as
`.RehearsalBuild` is allowed in `studio.ui.hub.device` and blocked in
`studio.ui.hub.dev`. Keep conservative substring checks for permissions,
links and other non-class attributes. The runner checks emitted link, strip and policy classes as well as the six
excluded outer names against Jump.kt output and probes every emitted class,
including nested and compiler-generated names. Update the exclusions when
declarations change. The pinned release audit selects the release build type.
No beta caller is established here. For beta use its own merged manifest,
APK and any distributed bundle. Pass a null mapping only for an unshrunk build.
Tests use staged XML, mappings and ZIPs containing short marker strings. The raw
DEX scan can flag path literals and miss a marker when unrelated bytes look like
the start of a longer name. Verify the actual type table before relying on it.
These checks do not parse DEX structures or establish release safety.

Still open are Gradle variant resolution, host and banner wiring, P49.06 and
P49.10 integration, P45.15 entitlement and P46.02 consent adapters, actual ID
and save isolation, merged manifest and package verification, beta task wiring,
real outbound exclusion and device evidence. Retain P25.25, owner GO, approved
immutable P26.01, P42.25 GO, F0 enrollment, H3 independent recovery and inherited
holds. No formal JVM or BUILD acceptance.
