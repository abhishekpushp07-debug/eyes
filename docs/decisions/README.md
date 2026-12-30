# Architecture decisions

Use the [template](ADR-0000-template.md). Keep each decision to one page.
Before breaking a law, record the proposal here and stop for the owner's approval.

- [ADR-0001](ADR-0001-stack.md) pins the tools, SDKs and library versions.
- [ADR-0002](ADR-0002-module-graph.md) limits dependencies between modules.
- [ADR-0003](ADR-0003-titles-are-data.md) keeps each story in a data pack.
- [ADR-0004](ADR-0004-host-and-tests.md) supplies the Compose host and test harness.

- [ADR-0005](ADR-0005-path.md) accounts for two ARM copies of AndroidX Graphics Path.
- [ADR-0006](ADR-0006-test-dispatchers.md) shares the kernel's dispatchers with the JVM test kit.
- [ADR-0007](ADR-0007-golden-json.md) compares JSON in test fixtures.
- [ADR-0008](ADR-0008-title-model.md) keeps serialization out of the kernel.
- [ADR-0011](ADR-0004-save-policy.md) sets the automatic save and update policy.
- [ADR-0012](ADR-0005-save-integrity.md) defines the integrity check for local progress.
- [ADR-0013](ADR-0013-cli-save-inspection.md) uses the engine in the CLI for save inspection.
- [ADR-0014](ADR-0014-simulation-cli.md) runs the simulation through the writer CLI.
- [ADR-0015](ADR-0006-engine-api-v1.md) proposes the engine versioning rule and records its open conditions.
- [ADR-2024](ADR-2024-evidence-lexicon.md) checks evidence copy against the real title reader in tests.
- [ADR-3057](ADR-3057-sealed-packs.md) seals a build for invited players and keeps its keys.
- [ADR-3051](ADR-3051-room-for-book-3.md) gives every Book 3 phase one table in a pack and raises the ceiling of engine types to 120.
- [ADR-3062](ADR-3062-sound-bench.md) plays the sound bench from decoded layers and its own track, without Media3.
- [ADR-3065](ADR-3065-book3-modules.md) adds seven empty modules for the crews of Book 3.
- [ADR-3065B](ADR-3065B-words-of-book3.md) gives each phase of Book 3 its own file of words in three languages.
- [ADR-3067](ADR-3067-timeline.md) lets the player lay a timeline himself and names a silence by both its ends.
- [ADR-3073](ADR-3073-a-second-road.md) lets a finished season be played again from a named turn, in a save of its own.
- [ADR-3051](ADR-3051-room-for-book-3.md) gives every Book 3 phase one table in a pack and raises the ceiling of engine types to 120.
