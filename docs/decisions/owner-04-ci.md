# Owner decision 4 · Hosted checks

Accepted 24 December 2026 for P01.16 and P11.21.

Both pockets are `pending-device`. Each waits for the first green run on GitHub.
Local results can establish the test behavior, but cannot establish a hosted run.
Other pockets can proceed.

Run `gate.yml` on pushes to `main` and on manual dispatch. Run `nightly.yml`
only on manual dispatch. Its two Linux jobs compare the 400-season result
with the same committed digest using Java 17 and Java 21. Keep both workflows
read-only and private test output off the hosted logs.
