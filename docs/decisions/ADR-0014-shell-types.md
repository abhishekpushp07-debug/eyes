# ADR-0014 · Keep the phone stack typed

The host accepts kernel identifiers at its public navigation boundary. An
implementation dependency on the engine hides these types from plugins.
Recreating them in the shell would split validation and equality across modules.

Expose the existing kernel through the phone API. Keep the persistent collection
implementation internal to the shell. Use the catalog's existing immutable
collections pin so that a predictive gesture can retain the initial stack without
copying it. Neither dependency introduces Android into the kernel. Plugins still
communicate through the host.

Remove the kernel edge if the engine re-exports all required identifiers. Remove
the immutable dependency only with an equivalent snapshot strategy. In either
case update the graph and exercise navigation, cancellation and restoration.

The phone also uses the existing Activity Compose pin for cancellable platform
back events. Keeping that dependency in the shell prevents every app from
registering its own callback. Remove the edge if the root supplies the event
stream directly.
