# P50.19 · Unavailable features

Test-only proposal for A3. The two required checks remain open. The eleven rows in [the draft checklist](docs/book2/not-in-this-build.md) correspond to eleven JVM methods. Three further methods inject disabled or ambiguous controls, broken copy, a loading indicator, extra actions, extra panes and unknown media. See each row for the taps to reproduce.

`walkEdge` accepts a fresh `EdgeUi` session and a separately specified expected screen. The adapter must capture every visible label, control, pane and media identity in order, settle one frame after each action, deliver the clock step, and supply detached snapshots. Record disabled controls by zero-based position in the full action list. A stale, blank, or incorrect final screen fails equality. Unreadable menus and duplicate, missing or disabled navigation targets fail before a tap. The wide check compares narrow, expanded and restored observations. The selected widths and 30-second sample are synthetic test points.

`SyntheticMenu` exercises the pinned app function `titleLexicon`, model defaults and kernel template substitution. The sample episode rows use two different sets of words and actual numeric substitutions. Only the sample episode path has a second translation. The test menus, navigation, availability flags, pane labels, names and copy are invented examples. Their clock is inert. The walks exercise the observer, with no real application evidence. Keep this code in the test tree.

## Reproduce

Use Bash with JDK 21. Set `BASE` to the unmodified checkout at `5318a2bce38e7d2a08aaed51390d89613e977155` and `LIB` to the existing compiler directory containing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3. Run in this proposal directory. Compile the pinned app function in the same module because it is internal.

```bash
set -eu
mkdir -p build
K="$BASE/kernel/src/main/kotlin/studio"
M="$BASE/script/model/src/main/kotlin/studio/script/model"
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" -d build/test.jar \
  "$K"/kernel/{Lexicon,Log,Outcome,Problem,SourceRef}.kt "$K"/logging/{Log,MissingKeyLog}.kt \
  "$M"/{LexKeys,Lexicons,NearestKey}.kt "$BASE/app/src/main/kotlin/studio/app/TitleLexicon.kt" src/test/kotlin
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.app.NotInBuildTest
```

## Still required

Reproduce against P50.02 and P25.22 with the actual interface, a trusted pack and language inventory, independently reviewed title wording, accessible descriptions and transcripts, authorization by exact placeholder name, and real frame and progress observations. Require a bounded transition trace to rule out hidden waits between samples. Check service activity separately, including P44.21. No server, purchase, delivery, device or outbound behavior is tested. P43.07 and P43.11 remain held pending the D/J compatibility review. Preserve P25.25, owner GO, approved P26.01, independent P35 and P42 checks, P42.25 GO and the P50 owner decision. Preserve CAST-01, LOG_ROW and the 2D fallback.
