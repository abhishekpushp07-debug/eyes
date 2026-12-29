## Tools · proposed P49.24 addendum

Keep the rest of the edition intact. Use these scopes for its six tool entries.
All limits are strict. Compare positive elapsed monotonic nanoseconds before rounding.

| Operation | Builder limit | Proposed CI limit | Measuring pocket |
| --- | ---: | ---: | --- |
| Clean compile, full title, empty output cache | <3 s | <9 s | P49.24 |
| Recompile after one wording edit | <300 ms | <900 ms | P49.24, P49.02 |
| Find a route to any reachable line | <2 s | <6 s | P49.24 |
| Reach check after save | <1 s | <3 s | P49.24 |
| Run the complete pre-sharing check | <60 s | <180 s | P49.24 |
| Produce a storyboard for one episode | <120 s | <360 s | P49.24 |

The proposed CI margin is three times each builder limit. Confirm it on the intended hosts.
A CI pass cannot stand in for the builder run. For formal evidence retain the machine class,
run ID, revision, workload, cache state and each raw duration. Keep failures and incomplete
runs visible. Synthetic readings have no acceptance or ledger standing.
