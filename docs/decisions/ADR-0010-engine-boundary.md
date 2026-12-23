# ADR 0010 · Engine API version zero

Accepted at P08.24.

The VM is the writer of story state. UI callers submit inputs and consume a step or a query. Cursor advancement, item insertion, and inventory edits become internal. Their implementations assume validated instructions. Calling them separately could bypass evidence checks or lose replay events.

Pin-use history retains the interaction index. Its constructor and grade are internal because only the engine needs to know how the writer graded a specific pin. Consumers should use the interaction view for current choices. Replay failures and invariant checks return persistent lists so even a caller holding a mutable source list cannot change a published result.

The changes precede the first API freeze. There are no external callers of the removed helpers in this checkout. Future changes require a commit explanation. Removing a signature or changing it also requires a decision record.

Setting a question aside keeps it open. The unused dismissal close reason has been removed. The attempt retains the dismissed bit until a final outcome is recorded.
