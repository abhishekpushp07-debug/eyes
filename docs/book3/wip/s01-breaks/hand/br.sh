#!/usr/bin/env bash
# br.sh <module> "<numbers>" classes... : two at a time over the classes in $S/q
S=/tmp/claude-0/s/821254206980/scratchpad; D=$1; N=$2; shift 2
sed '/^while \[ \$# -gt 0 \]/,$d; /^exec 8/d' $S/q.sh > $S/brenv.sh; . $S/brenv.sh
export CP=$(cls $D test):$W/$D/src/test/resources:$(main):$(for m in $MODS; do echo $E/$m/build/resources/main; done | paste -sd:):$(for m in $MODS; do cls $m test; done | paste -sd:):$LIBS
cd $W/$D
one(){ n=$1; shift; out=$(BRK=$n timeout 300 java -Xmx1400m -cp "$CP" org.junit.runner.JUnitCore "$@" 2>&1); sum=$(echo "$out" | grep -E '^OK|^Tests run'); echo "$n $([ "${sum:0:2}" = OK ] && echo GREEN || echo red) $sum $(echo "$out" | grep -oE '^[0-9]+\) [A-Za-z0-9_ ]+' | cut -d' ' -f2- | head -4 | paste -sd,)"; }
export -f one
printf '%s\n' $N | xargs -P ${PAR:-2} -I{} bash -c 'one {} '"$*"
