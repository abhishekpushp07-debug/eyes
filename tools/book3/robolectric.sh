#!/usr/bin/env bash
# Android for the picture tests. Robolectric asks Maven Central itself, past Gradle's mirror, and gets HTTP 429 here. It looks in ~/.m2 first,
# so this puts the file there: from the mirror of central-mirror.init.gradle.kts, checked against its SHA-512. Once per computer, 250 MB.
#   tools/book3/robolectric.sh [version]     the version stands in the failed test's report
version=${1:-17-robolectric-16653203-i7}; name=android-all-instrumented-$version
path=org/robolectric/android-all-instrumented/$version
from=https://maven-central.storage-download.googleapis.com/maven2/$path; to=$HOME/.m2/repository/$path
[ -f "$to/$name.jar" ] && { echo "there already: $name"; exit 0; }
mkdir -p "$to" && new=$(mktemp -d "$to/.new.XXXX") || exit 1
trap 'rm -rf "$new"' EXIT
for file in "$name.pom" "$name.jar"; do
  want=$(curl -fsS --retry 3 "$from/$file.sha512" | cut -c1-128) && curl -fsS --retry 3 -o "$new/$file" "$from/$file" || { echo "not reached: $file"; exit 1; }
  echo "$want  $new/$file" | sha512sum -c --quiet || { echo "damaged: $file"; exit 1; }
done
mv "$new/$name.pom" "$new/$name.jar" "$to/" && echo "ready: $name"
