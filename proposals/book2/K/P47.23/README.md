# P47.23 · Three phones

Read `docs/book2/devices.md` alongside the P47.22 preview. The group order follows its 26 steps.
All durations are planning allowances. The phone combinations are suggestions and might leave
a required tier outstanding. No procurement, device, live, store, approval or integration step ran.
P47.22 and the P25.25, owner GO, approved immutable P26.01 and P42.25 GO holds remain open.

From this pocket run `python3 -B -m unittest discover -s verification -v` with Python 3.11+
and sibling P47.22 available. It compares all 26 names in order against the dry plan and
checks the three equipment descriptions, their purposes and the emulator restriction.

For step 26, `verification/clip_inputs.py` checks two synthetic records against a saved plan.
Pass `check_clip_inputs(plan, entry, everyday)` the six named inputs in the guide as a dictionary.
Each phone supplies a tuple of its P47.22 `wrongSeeksOf50` Reading, key frame and 50 ordered
(requested, printed) pairs. Use None for an unreadable print. Keep original timings with the raw run.
The check reuses P47.22 and trusts the saved order from P48.24. It never generates requests or
proves that the plan, physical phones, fixture mapping or observations are genuine.
