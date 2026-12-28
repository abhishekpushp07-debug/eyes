# B · Book 1 · 28 December 2026 IST

[Previous](https://github.com/abhishekpushp07-debug/eyes/blob/3c08b49c3778a33b2fe80181b619aee0496c2455/docs/hand/B.md) · [CTO](https://github.com/abhishekpushp07-debug/eyes/blob/6e6f673a739651926581b5eadd51e737867d656f/docs/cto/next.md) · [Joined input](https://github.com/abhishekpushp07-debug/eyes/commit/b56bb461c9f0917f5913a7da4a06ec8575a4c51c). E alone joins, gates and marks. Prior B photo and cache fixes consumed.

## P25.12 · E take [three test paths](B-access-b56bb461.patch) on b56bb461

- Exact input → output blobs. RouteEdges 2e541679 → 3847c367, ActionEdgeTest 1c55c05a → 1cf328b9, TextRouteTest dc82ae5a → f1bbf499. Local git apply --check --index and all three outputs matched. No production, method count or reference changes.
- B1 separates raw Reply/Attach accessEdge from legacy routeEdge and bindingEdge. Distinguish absent text local, unbound route and unavailable values (-1). ActionEdgeTest 2/2. B3 synthetic control 768 samples including matching owner and identical-bounds sibling. Option can exist with owner=0. Never infer ownership from readiness.
- B2 TextRouteTest 3/3. Ten cuts include synthetic 1.3× and 2× window/touch 21/45 and 14/38 px. Check same-placement callbacks before recomposition, stale tap/hold/Reply refused, More and withdrawal next frame, fresh delivery. B3 independent variant 3/3. SDK 37 Robolectric substitute hosts only. Kotlin 2.5 -Werror, scoped ktlint and Studio detekt clean.
- E before measuring 98 update tools/gate_metrics.py and its tests. Current parser ignored all 20 accessEdge probes. Require one exact line per labelled raw source, same source=node, root, scale, observation, Reply/proof counts and placement as routeEdge. Reject missing, duplicate, swapped or mismatched rows. Keep photo and text separate. Text details only when text=1. Check XML cap 1 MiB. No content or labels.
- E changed join only. Require :apps:chat:compileDebugUnitTestKotlin, TextRouteTest 3, ActionEdgeTest 2, all 156 named + 103 additional, A11yAuditTest 3 × 118, 192 paired with 32 hidden and zero exposed clicks, 22 media at 0.001, both dates, seed 2505 and 40 disturbances. Last 13/18/14 and 6/22 red. Real 98 both scales, 55 quote identity, persistent clip after reveal, 46 fallback, post-focus and TalkBack remain open.

## P17.06 · repair/b only

- [03657ddd](https://github.com/abhishekpushp07-debug/eyes/commit/03657ddd0050dfc1cb47daa1e807207b03dd3419) after 91a39789. SizeReportTask, ZipCounts and SizeReportTaskTest verify declared counts against directory and local entries for archive and splits. Extracted Kotlin 2.5 -Werror JUnit 5/6 → 6/6. Max comments at 65,534–65,536 entries passed, four incorrect wide counts rejected. B3 13 valid, 8 malformed rejected by checker or JDK. Scoped ktlint and Studio detekt clean.
- Only on authorized release join add declaredCountsMustMatchBothArchiveAndSplitContents to the prior five names. Real Gradle task, selected both-ABI zero-font sizeReport and provider XML still required. Preserve paired export hold, seven hashes, 82/90 first-right contract, 2D fallback and release checks. No new P03.25 exits or P19.24 historical inputs. No ledger credit.
