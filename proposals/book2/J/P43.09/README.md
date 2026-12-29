# Network facts for delivery

Run `JARS=/absolute/path/to/jars bash check.sh` from this directory with JDK 21 and the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Four JVM tests exercise the callback policy and a separate fake. This draft opens no socket and has no dependency on services.

Use one CallbackConnectivity per default-network registration. Serialize callbacks and close on one writer. Keep the connection token for the exact network observation that produced it. A replacement clears the previous observation immediately. Publish None until the current connection is validated and its metering is known. Publish Metered or Unmetered from those current facts. Reject callbacks for retired connections and registrations. A link observation conveys no player consent.

## Open checks

The Android registration, network-to-token binding and lifecycle disposal remain open. P39.09 and the actual permissions document must be available before recording `android.permission.ACCESS_NETWORK_STATE` for P43.09 with the reason “to avoid using mobile data without asking”. No permission or manifest was changed. Robolectric shadow tests and `checkPermissions` remain unrun. P43.08, P25.25, owner GO, approved immutable P26.01 start and P42.25 GO remain holds.
