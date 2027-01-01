# P48.02 · Player boundary policy

From the checkpoint root run `bash K/P48.02/run.sh lib build-boundary` with JDK 17+, the
existing Kotlin 2.5.0 compiler, stdlib, supporting jars, JUnit 4.13.2 and a fresh output path.
Use proposals/book2/K in a checkout. This is a proposed policy and synthetic JVM fixture.
The file at the planned task path contains a pure function. No task has been registered.

## What the proposed check guards

- Enrol modules from an independent, approved project list. Require one inventory for every
  enrolled module. The Book 1 graph plugin at 5318a2bce38e7d2a08aaed51390d89613e977155
  filters projects with children. Adding `:media:video` makes `:media` a parent, so explicitly
  retain both. Compare names before counts. Never derive enrollment from the reports.
- Supply a parsed Kotlin import's relative file, one-based line and qualified name before
  any alias. The verification harness uses the existing compiler parser on synthetic strings
  only. The policy has no compiler dependency. Production collection still needs complete
  source coverage, including generated code, Java, malformed source and qualified uses.
- In direct edges include declared and selected project paths and versionless external
  group:name coordinates. Keep direct Media3 ownership in `:media` and `:media:video`.
  Only `:app` and `:apps:evidence` may depend directly on the video module. Its project
  inputs are limited to `:kernel`, `:script:model`, `:platform` and `:media`.
  Check every direct project path against the independent enrollment. For example, if
  both lists omit `:platform`, a declared `:media:video -> :platform` edge still exposes
  the omission. An unexpected report cannot enrol its project. External coordinates
  such as `org.example:platform` need no project entry. Keep test dependencies separate.
- In resolved coordinates include all direct and transitive external components. Reject
  Media3 UI imports and the media3-ui artifact family everywhere. Other Media3 libraries
  can be present transitively because a consumer packages the media implementation.
  This gives it no right to import those types. Retain the existing Book 1 sound player
  and the pinned media3-exoplayer dependency. A new UI module name needs policy review.

## Why 29 reports can hide a missing project

The documented plan starts with 22 projects and adds six at P26.04 and one here.
The pinned settings include a 23rd project, `:ui:settings`. Keeping it gives 29
names after the six additions and 30 after adding `:media:video`. Filtering that
last projection to leaves gives 29 reports, omitting the sound project `:media`.
Those 29 names differ from the documented 29 by exactly one substitution.

The fixture checks each omission and each same-size substitution of the grouping
path `:services` for a named project. Its lists are static projections. Keep both
media projects and `:ui:settings` pending an explicit decision on the approved
roster. Neither projection establishes the evaluated Gradle project set.

## Open work

The collector must reject unresolved inputs, reconcile every variant, identify substituted
modules and check inventory contents. Presence of a module record cannot prove completeness.
Before integration review the settings and modules.toml changes, register checkMediaBoundary,
wire gate, update docs/gate.md and run both BUILD checks including the two negative controls.
No Android build, real source or dependency scan, graph proof, release or formal acceptance.
Retain P48.01, P01.07, P26.04, P43.04, P45.06, P25.25, Book 1 owner GO, immutable approved
P26.01, P26.25, independent P35 and P42 reviews, P42.25 GO, chapter holds and P50 owner GO.
Keep CAST-01, LOG_ROW, level 0 and the 2D fallback. No ledger change.
