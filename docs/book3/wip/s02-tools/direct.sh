#!/usr/bin/env bash
# direct.sh <args file> [-Dkey=value...] <test classes...>: runs compiled tests of an Android module again without Gradle and without its lock
a=$1; shift; { read -r dir; read -r java; } < "$a.dir"; props=(); while [[ $1 == -D* ]]; do props+=("$1"); shift; done
cd "$dir" || exit 1; JAVA_TOOL_OPTIONS= exec "$java" "@$a" "${props[@]}" org.junit.runner.JUnitCore "$@"
