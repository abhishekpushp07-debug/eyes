#!/usr/bin/env bash
# ci.sh "<title>" "<body>" files...   One commit of our own, with the lines the house wants.
t=$1; b=$2; shift 2; git add -- "$@" && git commit -q -m "$t" -m "$b
[skip ci]" -m "Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01FchHRoCrY68Hbh7d3gVYrX" -- "$@" && git log -1 --format='%h %s'
