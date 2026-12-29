# One ahead

Run `JARS=/absolute/path/to/jars bash check.sh` with the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Keep the P43.02 sibling directory beside this proposal. The runner compiles the port and scripted transport with the policy and owner. Run the sibling check separately for the port contract.

## Demand and access

The coordinator supplies a trusted ordered catalogue and increasing epochs, including equal reissues. Entry into a ready chapter N can stage only N+1. Finish and foreground between chapters require a recorded finish for the same title. Only an explicit current request or integrity retry can start the current chapter. Current demand has priority. On a newer entry, finish or foreground snapshot for the same chapter, re-evaluate the selected file under the current request. Retain it only if the predecessor remains complete and the file remains first in the refreshed manifest, with the expected status, version and room. All files in one chapter share the title release version. Recheck remaining files after every rescan. Staging changes no completion record. The preceding chapter must still be complete on the same title for access. Release, ownership and cadence checks remain upstream in P43.07.

Use one serialized, non-reentrant app writer. Send network, setting and space changes through conditions independently of chapter events. Keep one journal for the service and give it an independent monotonic generation. The fixture maps chapter files to versioned transport IDs. A trusted Verified event requires full progress, then the owner must rescan through the port and settle the exact operation before requesting the next file. An integrity failure requires stop, owned discard, rescan and an explicit retry. Each file needs fresh one-time permission on a metered network under default settings.

## Replacement

Warm handover preserves outstanding demand and its Stop. Trusted setup can abandon the exact ticket or commit its named client. Creating a new owner over the same service journal retires both the previous client and any proposed client. The journal retains the operation, transport attempt, producer epoch and service generation. A selected replacement may only drain or rescan that operation and consume its receipt once. A new live client and selection must establish fresh authority. The tests replace the owner at each of seven phases, including before start, during transfer and after verification. The original constructor without a transport remains a control for the simulated acknowledgment tests.

These are isolated JVM fixtures. They assume synchronous acceptance or refusal, trusted catalogue facts and a scripted verification result. Durable journal writes, independent storage inspection, actual file verification, process death, the real channel, device behavior and product integration remain open.

### Recovery control

Trusted setup obtains each client from the current owner's `openClient()`. Replacing an owner rotates a session token in the journal. The journal has no pointer back to the old owner and needs no callback from it. Even a previously unused client or a client of another journal with matching site and generation cannot be installed. The service generation must still match on every turn.

A cold replacement rejects selection until the exact old operation settles and a new live client is installed. Reissue with a higher producer epoch and obtain new approval if needed. If another attempt now occupies the same unit, recovery keeps the receipt pending and does not cancel the occupant. This control assumes the same in-memory journal and transport survive. It does not demonstrate disk recovery or a killed process.

### Refusal before acceptance

Reservation and start each inspect global occupancy and the exact versioned state. If a valid request cannot reserve the slot, keep the request but drop its one-time mobile permission. If another writer took the slot after reservation, the file was installed, integrity now requires explicit retry, or the fake declines a start, the owner clears the unstarted reservation and its one-time permission. It never adopts, stops or discards a foreign transfer. Reissue with a higher epoch and request new mobile permission when required. The script accepts or rejects within a single writer turn. An ambiguous result from an asynchronous store still needs reconciliation before releasing the slot.

Only a verified attempt survives rescan. Once discard is confirmed, an external installation before or after rescan cannot give the old owner credit for that file. The coordinator must supply fresh facts. Completion checks compare title and chapter explicitly even when the supplied set orders by chapter alone.

The active transfer carries its original retry status. A later background update cannot erase explicit retry authority, and a new retry request cannot grant that authority to an existing ordinary transfer. Cancel and drain the obsolete transfer before starting the authorized retry.
