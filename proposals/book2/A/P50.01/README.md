# P50.01 · Beta test and placeholder inventory

The fixed roster names the 11 test classes in Phase 50 by module and qualified name. Removing a required source from a synthetic inventory leaves a failing line for that class even if its result survives. A placeholder must be absent or match an approval for that exact id and digest. An unlisted placeholder fails by id.

Create one fresh `BetaInventory.Snapshot` for a selected beta build and pack set. Pass `check` independent, detached lists from that invocation.

- Select the required classes only. Discover each source and its nonempty, distinct test method names separately from the runner. Use names without the runner's trailing `()`. For a parameterized suite, supply the complete, independently expected case names.
- Supply one current result per suite with all counts, uncaught exception status and individual cases. Preserve duplicate sources, reports and cases. Bind the module and suite from the expected task and class.
- Supply a complete policy with one rule per tracked id. Use a null digest for absence only. A non-null approval permits the exact version or absence. Resolve owner approvals independently of the scan. The provisional id grammar allows ASCII letters, digits, dots, underscores and hyphens, starting with a letter or digit.
- Supply a complete scan of every packaged placeholder or null for missing evidence. Only a completed scan can establish absence. A scan with an empty list represents no placeholders.

Use `readBetaResult` for one Gradle JUnit XML stream per expected suite. Close the stream after use. The reader accepts a single testsuite and up to 1 MiB per file. It rejects DTDs, external content, namespaces, unsupported elements and nested suites. Malformed or unreadable streams yield a failing record. Preserve every record, including failures. A missing file yields no record. The report retains numeric diagnostics without printing XML, method names or captured output.

Print each `Report.facts` item on its own line. Fail this check when `Report.failed` is true. Neither test execution nor placeholder approval can be deferred to a device or service.

## Reproduce

From this folder use JDK 21 and set `LIB` to the absolute path of the existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.buildcheck.BetaInventoryTest
```

## Open checks

Synthetic records only. The snapshot token relies on trusted producers. It cannot prove freshness, source discovery, suite selection, archive completeness or owner authority. Bind every producer to the same build and pack set. Reconcile the roster with the approved beta TOML before wiring the Gradle task. Run deletion in a scratch branch and an unapproved-id check against actual generated inputs.

The six binding reports and fallback counts, campaigns, boundary tasks, audits, documents, ledger count and budgets with pending-device and pending-live states remain open. Keep P25.01, P26.02 and P43.25 through P49.25 as prerequisites. All Book 1, chapter and owner gates stand. No release or acceptance claim.
