#!/usr/bin/env bash
# Unpacks Book 2's work orders (its sealed contracts) into build/book2/. Read only the pocket you need:
#   awk '/^## /{p=($2=="P48.04")} p' build/book2/phase-48.md
cd "$(git rev-parse --show-toplevel)" || exit 1
git fetch -q --depth 1 origin orders && mkdir -p build/book2 && git show FETCH_HEAD:Studio-Book-2-Kit.zip > build/book2/kit.zip &&
python3 -I - <<'P'
import zipfile, pathlib
z = zipfile.ZipFile('build/book2/kit.zip')
for n in z.namelist():
    if n.startswith('repo/docs/book2/') and not n.endswith('/'):
        pathlib.Path('build/book2', pathlib.Path(n).name).write_bytes(z.read(n))
P
rm -f build/book2/kit.zip; ls build/book2 | head -40
