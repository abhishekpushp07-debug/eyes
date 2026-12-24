---
name: lean-context
description: Resume, build, debug, audit, and verify ongoing multi-pocket software or asset projects efficiently without lowering quality. Use for checkpoint-based work, Golden/Diamond Rules, requests to minimize credits or avoid repeated context, and staged delivery. Prefer narrow reads and evidence-backed testing over repeated broad scans, redundant agents, or rerendering.
---

# Lean Context

Optimize cost per **verified deliverable**, not tokens or pocket count in isolation. Preserve accuracy, safety, privacy, approvals, and acceptance criteria.

## Resume
1. Read the applicable instructions, latest authoritative checkpoint and current pocket specification. Resolve conflicts by inspecting the newest source. Read more only when needed to understand dependencies or verify an invariant; do not reread the entire history by default.
2. Check for overlapping active edits. Work on an isolated, reversible slice. Inspect the relevant diff, contracts and tests before editing.
3. Choose the next useful unblocked pocket. Keep the original checklist IDs and acceptance criteria; do not invent completed work. When an external prerequisite is missing, record it once, move to an independent pocket, and retry only when there is new evidence.

## Execute
- Prefer the existing architecture, dependencies, helpers, cached assets and deterministic scripts. Avoid parallel agents, fresh codebases, duplicate media generation, or complete rerenders unless justified by a concrete need and permitted.
- Use ordinary reasoning/implementation for bounded tasks. If model selection is available, prefer the economical capable model (e.g. Sol 6.2 High); escalate to stronger reasoning (e.g. Astra 6.3) only for genuinely difficult, high-risk or unresolved defects. Never claim to switch a model when unable to do so.
- Change only files required for the pocket. Never introduce an unnecessary dependency, modify unrelated modules, or weaken a release gate to save resources.
- Batch independent, lightweight checks where practical and reuse prior validated artifacts if the relevant input, code, dependency, configuration, and environment fingerprints still match. A changed input invalidates dependent evidence. Do not rerun unchanged work merely to increase counts.
- Run targeted positive, negative and boundary tests for each change. Include affected dependency/contract tests. Run broader regression at integration or release boundaries, whenever a shared dependency changes, or when a narrow result cannot establish safety. Never delete, bypass or water down tests for a passing count.
- Where reports, rendered media or UI change, inspect the changed deliverable in its intended format. Reuse existing valid renders; rerender the affected output and any dependent output. Perform full final deliverable checks before release.

## Verify and checkpoint
- Distinguish locally verified, preview/integrator-reported, externally hosted, physical-device, pending, blocked and proposal evidence. Do not turn a simulation, fixture, plan or partial test into a real-world pass.
- Save a compact checkpoint privately: baseline/digest, pocket ID, files changed, tests and receipts, outcome, dependencies, rollback, next pocket. Preserve prior evidence and count unique acceptance passes only once.
- No public uploads, deployments, paid infrastructure or changes outside the authorized scope. Avoid publishing private records. Respect any additional project-specific constraints.
- Keep updates brief and grounded in test results. Do not promise uninterrupted execution or claim savings without measured comparable usage. Use available authorized usage records to compare cost per verified pocket across similar work; mark missing measurements unknown. If a repeated run has no meaningful progress, report the blocker rather than manufacture work.

For VV Interio Marine Experience Studio, read [references/marine.md](references/marine.md) before choosing a pocket or handing work to Emergent.
