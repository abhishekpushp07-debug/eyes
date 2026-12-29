# walk.sh <home> <test class#method...>: runs one test class of :app without Gradle.
S=/tmp/claude-0/s/146179328951/scratchpad; H=$1; shift; mkdir -p $H; cd /home/user/wt/a/app
CP=$(sed -n 's/^CP //p' $S/w/walkcp.txt); A=$(sed -n 's/^ARGS //p' $S/w/walkcp.txt)
WALK_HOME=$H exec /usr/lib/jvm/java-21-openjdk-amd64/bin/java ${M:+-DM=$M} $A -cp "$S/w/kc:$CP" org.junit.runner.JUnitCore "$@"
