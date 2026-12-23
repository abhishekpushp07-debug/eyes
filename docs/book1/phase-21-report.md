# Phase 21 checkpoint

## Measured on the D branch

1 complete and 24 blocked. The scoped checks passed
41 JVM cases and 0 Python cases. The counts exclude unrelated regressions
and private staging checks. See the named test classes below.

| Pocket | Status | Verified cases | Test classes |
| --- | --- | ---: | --- |
| P21.01 | blocked | 0 | — |
| P21.02 | blocked | 0 | — |
| P21.03 | blocked | 0 | — |
| P21.04 | blocked | 3 | SearchSurfaceTest |
| P21.05 | blocked | 1 | TimeSearchTest |
| P21.06 | blocked | 2 | AnswerableTest |
| P21.07 | blocked | 1 | ToolFlowTest |
| P21.08 | blocked | 1 | ToolFallbackTest |
| P21.09 | blocked | 2 | FilesPluginTest |
| P21.10 | done | 20 | FilesBindingTest, FilesReaderTest, FileDirectoryInputsTest |
| P21.11 | blocked | 1 | DocViewerTest |
| P21.12 | blocked | 2 | LogSelectionTest |
| P21.13 | blocked | 1 | ClockSurfaceTest |
| P21.14 | blocked | 0 | — |
| P21.15 | blocked | 0 | — |
| P21.16 | blocked | 2 | TimeAxisTest |
| P21.17 | blocked | 1 | QuestionBarTest |
| P21.18 | blocked | 0 | — |
| P21.19 | blocked | 1 | ArchiveThreadTest |
| P21.20 | blocked | 2 | SearchUiPrivacyTest |
| P21.21 | blocked | 0 | — |
| P21.22 | blocked | 0 | — |
| P21.23 | blocked | 1 | ToolsA11yTest |
| P21.24 | blocked | 0 | — |
| P21.25 | blocked | 0 | — |

## Pending

The mini fixture verifies the file directory and visibility policy in the compiler. The search and tool controllers still need live reveal integration, journey traces, screen captures and the device benchmark.

Device obligations are still open for P21.24.
No phase closure gate ran. For each open item, see its matching file in `docs/blockers/`.
