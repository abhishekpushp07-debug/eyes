#!/bin/bash
# where each chapter's writer stands: sizes of think.md and plan.md, lines written, and the check's last line
cd /home/claude/eyes-story
printf "%s  " "$(TZ=Asia/Kolkata date '+%H:%M IST')"; echo "ch · think (words) · plan (words, numbered lines) · check"
for n in 02 03 04 05 06 07 08 09 10 11 12 13 14 15; do
  d=/home/claude/dna/e$n; t=0; p=0; l=0; c="-"
  [ -f $d/think.md ] && t=$(wc -w < $d/think.md)
  if [ -f $d/plan.md ]; then p=$(wc -w < $d/plan.md); l=$(grep -c '^- \*\*[0-9]' $d/plan.md); c=$(python3 chapters/dna_check.py $d/plan.md 2>&1 | grep -m1 "^FAULTS" || echo "?"); fi
  printf "%s · %6s · %6s %4s · %s · %s\n" "$n" "$t" "$p" "$l" "$c" "$(ls $d 2>/dev/null | tr '\n' ' ')"
done
