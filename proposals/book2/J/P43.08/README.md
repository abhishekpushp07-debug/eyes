# One ahead

Run from this directory with Kotlin/JVM and the existing JUnit 4.13.2 and Hamcrest 1.3 jars. Set JUNIT and HAMCREST to their paths.

```sh
out=$(mktemp -d)
kotlinc services/core/src -Werror -cp "$JUNIT:$HAMCREST" -d "$out" &&
kotlin -cp "$out:$JUNIT:$HAMCREST" org.junit.runner.JUnitCore studio.services.core.PrefetchPolicyTest
```

The coordinator supplies one ordered catalogue snapshot per selection. Entry can stage the next chapter before completion. Between chapters, the finished chapter must be recorded for that title. Staging never adds a completion. The upstream access check still owns release, ownership and cadence.

Use one serialized DeliveryOwner for the app. The trusted producer supplies increasing epochs even for equal reissues. Send network and space changes through conditions independently of chapter events. A foreground selection for a new version replaces prior demand. A background event for a different chapter cannot displace a pending foreground file. The service supplies a monotonic generation independent of client identity.

The interruptedRescan test pauses after stop, discard and rescan. Try an unselected client, lose a prepare ticket and compare explicit abandonment with cold replacement. The still-live owner retains current demand and its Stop. The replacement client can consume only the recorded release once. A separate live selection and fresh permission are required for metered work under default settings. Cold replacement drops local demand too.

This is a JVM proposal for policy and interrupted cancellation. Transport confirmations are simulated. Cold replacement models only idle or rescanned operations. Earlier loss remains pending. Durable storage, independent generation tracking, real transport, successful installation, process death and integrated gate evidence remain open.
