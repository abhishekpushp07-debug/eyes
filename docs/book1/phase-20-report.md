# Phase 20 checkpoint

## Measured on the D branch

1 complete and 24 blocked. The scoped checks passed
42 JVM cases and 0 Python cases. The counts exclude unrelated regressions
and private staging checks. See the named test classes below.

| Pocket | Status | Verified cases | Test classes |
| --- | --- | ---: | --- |
| P20.01 | blocked | 3 | DecisionSheetTest |
| P20.02 | blocked | 2 | OutcomeRoutingTest |
| P20.03 | blocked | 2 | HeavyChoiceTest |
| P20.04 | blocked | 2 | PinDropTest |
| P20.05 | blocked | 2 | ManualPinTest |
| P20.06 | blocked | 2 | BoardTest |
| P20.07 | blocked | 2 | PinDetailTest |
| P20.08 | blocked | 1 | PinCardDataTest |
| P20.09 | blocked | 3 | PickerTest |
| P20.10 | blocked | 3 | ProofFlowTest |
| P20.11 | blocked | 2 | ProofFeedbackTest |
| P20.12 | blocked | 1 | PatiencePipsTest |
| P20.13 | blocked | 1 | ProofStripTest |
| P20.14 | blocked | 2 | PlayerPinsUiTest |
| P20.15 | blocked | 1 | DockBehaviourTest |
| P20.16 | blocked | 2 | UseFromDetailTest |
| P20.17 | blocked | 2 | RetryFeedbackTest |
| P20.18 | blocked | 2 | HintSheetTest |
| P20.19 | blocked | 0 | — |
| P20.20 | blocked | 0 | — |
| P20.21 | blocked | 0 | — |
| P20.22 | blocked | 0 | — |
| P20.23 | blocked | 2 | EvidenceA11yTest |
| P20.24 | done | 5 | EvidenceStringsTest in model and evidence |
| P20.25 | blocked | 0 | — |

## Pending

The episode journeys, theme captures and picker timings still need the player, UI host and physical device. P20.24 retains the existing single app-name override. The public model adds 31 neutral string keys, verified against the production reader.

Device obligations are still open for P20.22, P20.25.
No phase closure gate ran. For each open item, see its matching file in `docs/blockers/`.
