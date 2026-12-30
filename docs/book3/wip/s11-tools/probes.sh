#!/usr/bin/env bash
cd /home/user/s11 || exit 1
tools/book3/g.sh --continue :surfaces:testDebugUnitTest --tests '*FieldRestTest' --tests '*RaidProbe' --tests '*FieldUnderACallTest' \
  :app:testDebugUnitTest --tests '*DecoderProbe' --tests '*FieldKitTest' --tests '*FieldRoadsTest' 2>&1 | tail -90 | cut -c1-500
for t in FieldRestTest RaidProbe DecoderProbe; do
  f=$(find surfaces/build/test-results app/build/test-results -name "TEST-*$t.xml" 2>/dev/null | head -1)
  [ -n "$f" ] && grep PROBE "$f" | cut -c1-600
done
