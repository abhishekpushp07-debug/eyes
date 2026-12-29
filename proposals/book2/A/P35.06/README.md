# P35.06 · Title history

Use one `Snapshot` per selected profile, title and save revision. Bind its identity when reading results. Use the hub's one-based episode order and supply the selected save's exact ending text. The host must verify this mapping. It must discard old history and sheets on selection changes and route taps through the current history. Only its own completed rows can request the P35.13 “What you did” sheet.

Keep the existing episode names and formatted dates for reached rows. Render `notificationLine` in the notification style when present. Locked rows have only a number. Render `playSeconds` once below the list. If the projection returns null, keep the base page playable and use its unreadable-progress handling. Never substitute alternate story text.

At 5318a2bc, `HubTitle.reached` in `HubState.kt` includes the next episode even between episodes. `TitleScreen.kt` gives that row the “Not started” state. This proposal preserves that rule for contiguous progress. An active episode must be the first unfinished one. Later rows never request names, dates or results. Availability gates from P39.11 remain separate.

## Reproduce

Use JDK 21 with the local Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Point `LIB` to the JAR directory and run from here.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.ui.hub.TitleHistoryTest
```

## Open checks

This isolated JVM proposal uses synthetic endings. At 5318a2bc, P10.23 catalog progress has play seconds and a result count. HubProgress omits play seconds. The P35.03 result adapter, P10.23 data path, P13.08 Compose rendering and P35.13 sheet still need integration. Verify Episode 5 line 281 on both real roads and capture TitleHistoryShotsTest with three done, one in progress and two locked. Official JVM and SHOT checks remain open. P25.25, Book 1 GO and approved P26.01 still apply.
