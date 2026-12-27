# P17.06 · Release font inventory for E

BUILD#1 stays open. EmojiShots 16/16 at 6e204398 and the earlier library scan do not inspect a release. The category totals and ten largest entries from SizeReportTask (blob 08a2196e) cannot exclude a smaller font. No selected pair was available to C.

Alongside the normal release size report, run the following with Python 3.11+ on the verified AAB and complete APK from the same selected revision. Pass the bundle first. Keep both rows with that report and the revision. Columns are artifact kind, SHA-256, archive bytes, direct files and font candidates. Match both hashes to the selected exports. A scan error, missing row or candidate requires investigation.

```python
import hashlib, pathlib, sys, zipfile
if len(sys.argv) != 3:
    raise SystemExit("Pass selected release.aab and release.apk")
bad = False
for arg, ext, marker in zip(sys.argv[1:], (".aab", ".apk"), ("base/manifest/AndroidManifest.xml", "AndroidManifest.xml")):
    path = pathlib.Path(arg)
    with path.open("rb") as f, zipfile.ZipFile(f) as z:
        if path.suffix != ext or marker not in z.namelist() or z.testzip() is not None:
            raise SystemExit("Invalid release input")
        entries = [e for e in z.infolist() if not e.is_dir()]
        fonts = 0
        for entry in entries:
            with z.open(entry) as member:
                magic = member.read(4)
            named = entry.filename.lower().endswith((".ttf", ".otf", ".ttc", ".otc", ".woff", ".woff2"))
            fonts += named or magic in (b"OTTO", b"ttcf", b"wOFF", b"wOF2", b"\0\1\0\0", b"true", b"typ1")
        f.seek(0)
        print(ext, hashlib.file_digest(f, "sha256").hexdigest(), path.stat().st_size, len(entries), fonts)
        bad |= fonts != 0
sys.exit(int(bad))
```

Direct entries only. Check nested payloads separately if present. A four-byte match can flag unrelated content. Inspect any candidate before deciding whether it is a font. This checks neither signing nor download limits.

C caught 12/12 seeded direct candidates in synthetic pairs, restoring zero after the trials. Independent review covered six suffixes, seven prefixes, sizes, counts and hashes. A text prefix triggered review and a nested ZIP demonstrated the scope limit. No release verdict.
