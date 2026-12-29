# P45.03 · Entitlements · isolated proposal

Run from the directory containing P45.03 with the local Kotlin distribution at `KC`.

```sh
mkdir -p build/l1
"$KC/bin/kotlinc" $(find P45.03 -name '*.kt') -d build/l1/ownership.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/ownership.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.EntitlementsTest
```

Use one instance per app-private no-backup file. Load at the service boundary, then query the immutable
snapshot offline. The verifier must return false on malformed input. On each read it must bind the signed package, product and purchased
state. Internal and beta grants come from build configuration only. They cannot be loaded from disk.
Use `owned()` for access and `purchased()` for settings. The latter returns only verified product
IDs from this snapshot, including a purchase that also has a grant. The host must bind the file to
the current account. Within services, `productsFor()` distinguishes an unknown episode (null) from
a free one (empty set) and returns a copy of the pass options for a paid one.
The fixture compares synthetic proofs. Production ID mapping, verifier wiring, the actual save-schema scan,
Android storage compatibility, integration and dependency gates remain open. Do not ship this proposal.


For the batch test with existing compiler jars, run `bash P45.11/check.sh` from the L
pockets directory with the inputs listed in P45.11. The same EntitlementsTest also
runs standalone above. A complete query must cover every verified disk purchase or
supply a removal reason for it. Unexpected removals, a rejected proof or a purchase
hidden by catalogue shrink reject the batch before replacement. The store snapshots
removal IDs before verification. Both removal paths reject a retired ID even if a
prior catalogue supplied a reason. Recording a current product preserves the hidden
proof. The 4,096-entry limit includes hidden purchases. At capacity a current proof
can be renewed, but an extra ID is rejected without rewriting the file. Migration
still needs a separate decision. Configured grants stay off disk.

If the file declares an unknown version, reads expose only free access and configured
grants. Recording, removal and reconciliation leave those bytes intact until a
compatible reader or migration is available. This also blocks acknowledgement of
new purchases on a downgraded client. A truncated current-format file still permits
recovery from a verified account query. The fixture exercises both paths.
