#!/usr/bin/env bash
# The Android image that Robolectric tests need. Robolectric downloads by itself and never sees central-mirror.init.gradle.kts, and Maven Central
# answers shared cloud addresses with 429. So it comes from the same official mirror, and must match the checksum that Central publishes.
set -euo pipefail
version=17-robolectric-16653203-i7
name=android-all-instrumented-$version
from=https://maven-central.storage-download.googleapis.com/maven2/org/robolectric/android-all-instrumented/$version
into=~/.m2/repository/org/robolectric/android-all-instrumented/$version
sum_pom=a0a92f902613e4ad5826cfb219d3ac83150946b5747af15c8e5d1a1fca27f9b76a53a04d8680033ba6a1f25112bd17d97e8650d688b9b4d075f065f637f9bb79
sum_jar=4f3f5dfe017d905949e5c1c1efaf77e9207032d156178a390f8e9f5079a82165b10368fcabd0ffef8b8960a50d1acbd442da10b43fa0564b9cff469308ce4ace
mkdir -p "$into"
for kind in pom jar; do
    file=$into/$name.$kind; sum=sum_$kind
    if ! { [ -f "$file" ] && echo "${!sum}  $file" | sha512sum -c --status; }; then
        curl -fsS --max-time 300 -o "$file.part" "$from/$name.$kind"
        echo "${!sum}  $file.part" | sha512sum -c --status || { rm -f "$file.part"; echo "robolectric: wrong checksum for $kind"; exit 1; }
        mv "$file.part" "$file"
    fi
    echo "${!sum}" > "$file.sha512"
done
echo "robolectric: ready"
