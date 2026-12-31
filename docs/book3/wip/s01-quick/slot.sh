#!/usr/bin/env bash
# slot.sh <command ...>: runs it as soon as one of two places is free, so that four processors do not carry nine compilers.
while :; do
  for n in 0 1; do
    exec 8>/tmp/s01-slot.$n
    flock -n 8 && { nice "$@"; exit $?; }
  done
  sleep 3
done
