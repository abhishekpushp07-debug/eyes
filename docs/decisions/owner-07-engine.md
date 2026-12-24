# Owner decision 7 · Engine access

For P11.24, allow 90 hand-written public top-level types. Keep one engine module. Retain the full compatibility dump. The [engine decision](ADR-0006-engine-api-v1.md) records the inventory, the eight allowed Android references, and the reason and narrow scope of each additional reference. Check Android imports and qualified uses as part of checkPurity.
