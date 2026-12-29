#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JARS:?set JARS to an absolute path to existing jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:-UsePerfData)
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
    -cp "$cp" services/core/src -d "$out/config.jar"
# Pass only a disposable public key and matching P46.17 fixture envelope to the JVM.
tests=studio.services.core.RemoteConfigTest
python3 -B - <<'PY' | java "${vm[@]}" -cp "$out/config.jar:$cp" org.junit.runner.JUnitCore "$tests"
from io import BytesIO
import os
import sys
from unittest.mock import patch
sys.path.insert(0, "../P46.17/ops/config/tests")
from test_build import VALID, build, pair
private, public = pair("rsa", modulusLength=2048)
print("".join(public.splitlines()[1:-1]))
with patch.dict(os.environ, L3_TEST_RSA_PEM=private):
    for source in (VALID, VALID.replace(b"0.25", b"0.00005")):
        doc = BytesIO()
        build(BytesIO(source), doc)
        print(doc.getvalue().decode())
PY
