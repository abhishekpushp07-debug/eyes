# Session B · Studio host and Tareekh

The full public Session B checkout is the second parent of this snapshot. Commit 93675e45933be88c1c3a6818498340841f5182aa preserves both Phase 13 histories. To inspect it independently from the active phone and surface integration, run the following from the main checkout.

```sh
git worktree add --detach ../eyes-b 93675e45933be88c1c3a6818498340841f5182aa
(cd .studio/session-b && sha256sum -c SHA256SUMS)
```

The source directory holds 340 changed project files relative to 7f67e18e3919cc45fa71a116aae7e10d54beb8a9. The main project ledger and blocker reports contain the latest recorded evidence. The branch omits restricted writer inputs, local credentials and generated build products. Screenshot fixtures are ordinary Git files. Session A owns final integration of overlapping interfaces. The full gate and real-device checks are still open.
