#!/bin/bash
# run.sh <plan> <module> [more gradle args]: the sleeping breaks of a plan in one build
cd /home/user/eyes-a; A=/tmp/s14/crew/a; m=$2
python3 $A/mut.py on $1 || exit 1
rm -f $A/$1-${m//\//-}.txt
tools/book3/p.sh ":${m//\//:}:test" --tests '*MutantRunTest' "${@:3}" > $A/$1.out 2>&1
python3 $A/mut.py off $1; grep -E "^exit|e: " $A/$1.out | cut -c1-300; python3 $A/mut.py report $1; git status --short | grep -i mutant
