#!/usr/bin/env bash
# br.sh <checkout> <module> "<numbers>" classes...
W=$1; M=$2; N=$3; shift 3; cd $W
one(){ BRK=$1 bash docs/book3/wip/s01-quick/run.sh "$W" "$M" "${@:2}"; }
export -f one; export W M
printf '%s\n' $N | xargs -P 2 -I{} bash -c 'one {} '"$*"
