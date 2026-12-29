# P41.16 · Merged semantics

From here with Kotlin 2.x and a JDK run

```sh
kotlinc *.kt ../P41.13/TargetSize.kt -include-runtime -d /tmp/robot.jar
java -jar /tmp/robot.jar
```

Supply only the merged tree. Mark spoken groups as containers. Expose actual
traversal stops. Keep the root stable across focus alone. Replace it on host,
content, traversal or action changes. Reject stale publication or lost focus
atomically at dispatch. Observe announcements without draining the host.
Names are case sensitive with whitespace folded. Paths are diagnostic only.

For a row reflow preserve the same immutable button nodes in reading order.
Report retainedFocus only for the actual accessibility focus. Across roots,
certify that only layout wrappers changed and the same host still owns the
same actions and traversal order. Otherwise return null. The robot rechecks
names, groups and node identities before continuing. Between inputs it can
act on the current focus without retraversing the focused row. A host with
no focus observation keeps the original traversal and change rejection.

After each traversal step report the actual focus, including moves made by
a reader completion callback. A different focus on the same tree or a new
publication during readback stops the input with Changed at its target path.
Start a fresh input against the current tree. A null observation on the same
tree means unknown, so the robot still relies on the traversal result and
the host's atomic check at dispatch. Across trees null always stops the walk.

The synthetic host uses P41.13 bounds to regroup six buttons at four widths.
Only the test host sees bounds. The robot receives nodes and actions. Real
ComposeTestRule, mini day one and its mutations, physical traversal and
assistive technology remain open.
