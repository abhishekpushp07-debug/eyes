# P49.07 · Packs down a cable

Run `bash K/P49.07/run.sh build-k3` from the checkpoint root or use
`bash proposals/book2/K/P49.07/run.sh build-k3` from the checkout root. Requires Bash 5,
GNU coreutils, cmp, JDK 17+ and existing Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in
`lib/`. The runner checks Bash syntax and uses ShellCheck if installed. Twelve platform cases
exercise a temporary fake phone. Seven additional checks in `verification/` compile P49.03
and P49.07 together and check selection across an edit, identical reinstall and marker reads.
No CLI dependency in platform.

`bash tools/dev/push.sh --dry-run demo 1 title.pack s1/e01.pack` prints the full plan.
For a local simulation, run the same script by absolute path with `--fake` in a private
disposable folder with `phone/` and `incoming/`. Supply a complete frozen synthetic set
in incoming, listing title.pack first, all episode pack paths and no index argument.
The script includes index.json automatically, skips byte-identical files and publishes the
decimal generation last under `phone/files/titles/demo/`. Use a single writer with increasing
positive generations. Before staging, the script checks every input and rejects nonregular
destinations such as a directory in place of the index. Run `bash verification/push-test.sh`
from this proposal to check refusal, retry and changed-only delivery without a phone.
Before the first rename the fake transfer compares each input again with its staged or
unchanged copy. If an input disappears or differs, retry from a complete frozen set.
A failed attempt may leave temporary files. They are never selected as unchanged copies.
After all renames the script compares every installed file again before advancing the marker.
The 20 shell checks include an interrupted second rename, loss of a reused pack during
retry and successful repair of just that pack. A failed marker size read or initial file
comparison stops the push before staging, even if the size looks valid. Only a comparison
status of 1 means the bytes differ. Retry explicitly with the same complete inputs and generation.
The comparison cannot prevent later changes. Keep the single writer.
A later I/O failure during rename can still leave mixed files under an old marker. Retry from
a complete snapshot. Only the guarded observer result may be consumed.
If writing or replacing the generation fails, the helper removes the temporary marker on exit.
Retry with the same complete inputs and generation. Already installed bytes need no further copy.

Use one serialized, non-reentrant debug observer and Installation per title.
Call evict on withdrawal, then install with a complete frozen inventory before
folder reads. Each installation creates a fresh snapshot even with identical bytes.
Return its current snapshot only while the independent watch selection is live. The
observer rechecks the selection after every folder read and reader callback, including
both marker reads even when the marker is missing or mismatched. A rejected plan stays
retired if its selector is restored. Keep its pending attempt until a newer grant voids
that exact occurrence, then use a fresh save. A superseded attempt leaves its marker
pending. An already
announced generation stays consumed across reinstallation. Use a strictly newer marker
to request another announcement.
The IO adapter reads bounded regular files relative to the pinned directory. The reader
callback must validate the index and each pack against the snapshot, returning false on a
bad result. Deliver the returned snapshot once, retaining the last good one on null.
Do not reopen mutable paths. Watch capture still requires enrollment before producer reads,
independent retirement on disappearance and return, and exact recovery of pending work.

This simulation uses synthetic bytes and reader callbacks. No bridge, Android file events,
real PackIndex, PackReader, bundled-version selection, durable recovery or dispatch.
Only debug source placement was checked. Restrict DevPacksTest to the debug test variant
when wiring Gradle. Actual variant wiring, release exclusion, full
lint and device proof remain open. Keep P49.03, P10.21, P25.25, owner GO, approved immutable
P26.01 and P42.25 GO, CAST-01 and 2D fallback. No formal acceptance.

A lost selection reply is not evidence of a bad file. Stop on the first such
I/O failure, without a second selection read or a file report. If folder I/O
fails, report the path only after confirming the exact installation. Failure
at either marker leaves that generation available for an explicit retry.
