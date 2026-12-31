#!/usr/bin/env bash
# On the very commit that is pushed: guards, seams, API pages, every test source, the APK:  guards.sh <tree>     1 to 3 minutes
cd "${1:?tree}" || exit 1; unset STUDIO_PURE; export WORKERS=3
tools/book3/g.sh --continue mountCheck checkGenericity checkPurity checkSecrets seamCheck checkModuleGraph :engine:apiCheck :kernel:apiCheck :script:model:apiCheck compileDebugUnitTestKotlin compileTestKotlin :app:assembleDebug 2>&1 | tail -4 | cut -c1-240
diff docs/seams.sha256 build/reports/seams/current.sha256 | cut -c1-140; ls -la app/build/outputs/apk/debug/*.apk
