# E · studio/e-23-24 · edition 15 · [23](../book1/phase-23-report.md) · [24](../book1/phase-24-report.md) · [25](../book1/phase-25-report.md)

JOINED 1 87c5d4cc83a3c3a65a40b0ae2e5544d1511062df

D’s signed Phase 22 at 3ae8ec05, B 9eed5b8d plus c536e556, C ae49bb36. This replaces the pre-amendment aba857b0. One run on `gate/e` judges the joined head and all timing limits. The owner’s app follows JOINED 2 and a rehearsal.

Core 19/19, overlap 114/115, picture checks 65/65. The only local miss was P20.09 at 39.236973 ms against 16 ms. The reference machine decides. The restored viewer close path passed 1/1 with simulated 3D.
The watcher reviewed one sheet of 215 changed screens. All nine comparison files match C. Module graph 23/23 after ADR-0022. Seams 20/20. Unconnected 0/1,092 in mountCheck and 0/1,096 in the independent scan.

After B’s 18:15 amendment the chat check reproduced all 24 references unchanged. The watcher approved the six changed surface captures on one sheet. All nine comparison images still match C. The first import check failed on the joined fixtures, then passed with 5/5 boundary tests after the scoped fix. Sound 22/22 and staging 3/3 routes. Unconnected 0/1,096.

Builder/checker/watcher rotate 1/2/3, 2/3/4, 3/4/1, 4/1/2. The last slot applies to U and picture or sound checks. [Waiting](E-waiting.csv) · [Questions](../questions/E.md)
- P23.07 · waiting · title_tests=8, independent_cases=12, mute_failures_caught=9 · check 3 · watch 4
- P23.08 · waiting · controls=3, release_previews=3, muted_previews=0 · check 2 · watch 4
- P23.09 · done · haptic_tests=5, capability_sets=4, permission_modes=2 · check 2 · watch 3
- P23.12 · done · tier_tests=1, descriptions=12, override=1 · check 2 · watch —
- P23.13 · done · registry_tests=3, fallback_apis=2, graph_modules=22 · check 3 · watch —
- P23.15 · done · glass_tests=3, capture_tests=1, captures=4 · check 3 · watch 4
- P23.16 · done · angle_cases=121, tilt_px=6, guard_mutations_caught=1 · check 4 · watch 1
- P23.17 · done · sensor_tests=2, purpose_mutations_caught=1, mutant_test_failures=1 · check 3 · watch 4
- P23.18 · done · fault_tests=3, timing_checks=10, delayed_ms=1040 · check 3 · watch 4
- P23.19 · done · frame_tests=2, ring_slots=600, ADR0009=1 · check 3 · watch 4
- P23.20 · done · governor_tests=4, deterioration_ms=3000, purpose_mutations_caught=1 · check 3 · watch —
- P23.21 · done · rate_tests=2, purpose_mutations_caught=1, mutant_test_failures=1 · check 3 · watch 4
- P23.23 · waiting · routes=3, inputs=106, hash_changes=0 · check 2 · watch 4
- P23.24 · pending-device · benchmark_compiles=2, audition_tests=1, scripted_checks=25 · check 3 · watch 4
- P24.23 · pending-device · expected_methods=4, partial_report_rejected=1, phones=0 · check 1 · watch 2
- P24.24 · pending-device · benchmark_compiles=1, host_script_cases=9, phones=0 · check 1 · watch 2
- P25.01 · waiting · reader_tests=7, suites=16, bad_readings_caught=20 · final evidence due · builder 1
- P25.02 · waiting · boundary_tests=5, fixture_names=4, full_runs=0 · controls only · check 2 · watch 4
- P25.03 · waiting · defined=90, first_right_settled=82, bypassed=8 · model only · builder 2
- P25.04 · waiting · mini_seasons=3, impossible_rules_caught=3, release_runs=0 · builder 4
- P25.05 · waiting · valid_prefixes=2, bad_prefixes=4, rewinds=2 · controls only · builder 2
- P25.06 · waiting · seed_rules=17, publication_cases=6, device_timings=0 · builder 3
- P25.07 · pending-device · scripts=8, tiers=2, boundary_tests=4 · builder 3
- P25.08 · waiting · journeys=10, retained=0, control_caught=1 · component only · builder 3
- P25.09 · waiting · budget_tests=6, mutations_caught=2, review_packs=6 · builder 3
- P25.10 · waiting · rule_tests=6, hosts=2, metadata_hits=2 · upstream release check red · builder 3
- P25.11 · waiting · scanner=4, fold=4, command=3 · final release due · builder 4
- P25.12 · waiting · lifecycle_scales=3, invalid_manifests=0, prior_truncations=5 · builder 4
- P25.13 · waiting · guide_rows=60, theme_pairs=6, missing_targets=0 · builder 4
- P25.14 · waiting · episodes=2, data_files=6, paired_kotlin=0 · joined journey due · builder 4
- P25.15 · waiting · public_reviews=267, review_tests=14, image_diff=0 · b8cd7595 inventory · builder 1
- P25.16 · waiting · pages=4, links=12, skipped_steps_caught=4 · builder 4
- P25.17 · waiting · commands=6, line_kinds=12, endings=16 · builder 4
- P25.18 · waiting · synthetic_exports=3, scan_rejections=2, extra_rejections=3 · builder 3
- P25.19 · pending-device · inventory=36, DEV=33, omissions=0 · builder 3
- P25.20 · waiting · scripted_log=2, listener=1, mutations_caught=2 · release proof due · builder 4
- P25.21 · waiting · profile_tests=1, tuning_changes=0, owner_observations=0 · builder 4
- P25.22 · waiting · events=29, bodies=4, missing=7 · with C · builder 2
- P25.23 · waiting · contracts=20, sources=38, refreshed_dumps=2 · builder 1
- P25.24 · waiting · rows=625, findings=578, phase_20_to_22_findings=0 · audit red · builder 1
- P25.25 · waiting · links=21, owner_runs=0, tags=0 · interim reports only · builder 1
