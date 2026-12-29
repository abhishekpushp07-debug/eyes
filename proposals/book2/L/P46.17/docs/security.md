# P46.17 · Offline configuration fixture

From P46.17 run `python3 -B ops/config/tests/test_build.py` with Python 3.11+ and the
existing Node.js runtime. All keys are generated in memory for the test. Never supply
an owner key. This draft has no signing command, output files, network or deployment.

Review schema.toml alongside code. Only the version floor, usage sample fraction, disable
rules, release delays and an optional notice key are allowed. A disable target is either
`"*"` for everyone or a nonempty set of listed models. The unreleased registry is empty.
The tests use synthetic ticks to check delay bounds. prod.toml is an inert test input.
The feature, model and notice lists and limits require owner and client review.

The test passes a disposable PEM through L3_TEST_RSA_PEM. The builder validates before
signing and writes one compact JSON envelope to a stream. Base64-decode payload and
signature. Verify SHA256withRSA (PKCS#1 v1.5, RSA 2048 bits or larger) over the exact
decoded payload before parsing the UTF-8 JSON. Validate against the same schema and
the installed build's limits before applying restrictions. Configuration never grants
consent, enables a feature, opens an episode or allows sending data.

P01.21, P46.01 and integration remain open. The owner keeps production private keys
outside the repository. Confirm key handling, minimum Android support, the pinned
public key, P46.18 cache and validation, and the production fixtures separately.
The test scans only this proposal for PEM private-key headers. A repository-wide
scan and the formal SIM check remain outstanding.
