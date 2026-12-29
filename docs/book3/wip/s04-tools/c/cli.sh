cd /home/user/eyes-c; O=build/pure
RT=$(ls /opt/s04/lib/*.jar | grep -vE 'embeddable|build-tools|trove4j' | paste -sd:)
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx700m -cp "$O/script/cli/main:$O/kernel/main:$O/script/model/main:$O/engine/main:$O/script/compiler/main:$O/sim/main:script/cli/src/main/resources:script/compiler/src/main/resources:script/model/src/main/resources:$RT" studio.script.cli.MainKt "$@"
