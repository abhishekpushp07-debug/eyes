# Diagnostic fixtures

Each `.story` file is named for the diagnostic it exercises. `# EXPECT 4` on its own line points to line 4 of the fixture. A settings line can end with `# EXPECT` to mark itself.

The corpus runs each fixture through the stage that owns its diagnostic. Settings and byte-level cases use their parser directly. The split-choice case uses a valid script to build an AST, then relocates one option across the branch boundary to exercise the assembler's safeguard.

Run `./gradlew :script:compiler:test --tests '*DiagnosticsCorpusTest'` to verify the corpus and regenerate `build/reports/titles/dsl-diagnostics.md`. Use that report to update the checked-in writer guide when a code or its guidance changes.
