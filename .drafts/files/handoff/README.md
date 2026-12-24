# Session B · Private integration inputs

Keep this folder outside the public repository. Start from the verified Session B branch and restore the 55 original private inputs supplied with the team kit. Work in a separate local checkout.

## Episode 5

The published P11.09 ledger refers to a private simulation rule that was absent from the initial handoff. The file `episode-5-private.patch` restores the three mutually exclusive outcome flags from the supplied script. It changes only the local rules file. In the disposable checkout, check it with `git apply --check /path/to/episode-5-private.patch` and apply it with `git apply /path/to/episode-5-private.patch`. Keep it out of Git. Run `./gradlew simTitles -Pstudio.sim.runs=4000`. Verify the first title's private JSON lists three ending totals summing to 4,000 and one passing exactly-one rule. An empty rule array cannot certify the ending.

## Save review

The public P10.01 through P10.25 history was preserved as published. The reviewed recovery draft contains the save, migration, history and associated Android adapters, CLI inspection, isolation and fault tests. This includes the P11.16 save-fuzz test. It is separate because the prerequisite pacing gate is still open. Check the patch against the documented base before applying it. Reconcile subsequent consumer changes with Session A. Retain all existing ledger rows, and keep blocked items open until their own final checks pass.

Physical phone work remains for the file contract, backup and restore, and the kill test. Use a disposable phone installation. No device evidence is implied by any local Robolectric or shell check.
