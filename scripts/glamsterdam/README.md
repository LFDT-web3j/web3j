# Glamsterdam SDK acceptance

This is the application SDK acceptance baseline for the upcoming Web3j 6.2.0 release.
The repository uses `6.2.0-SNAPSHOT` during development; release rehearsal artifacts
have their own coordinates and do not establish public 6.2.0 availability.

Run with Java 21, Python 3 and Docker:

```sh
python3 scripts/glamsterdam/run-client.py --client geth --fork amsterdam --output build/geth-amsterdam
python3 scripts/glamsterdam/run-client.py --client besu --fork amsterdam --output build/besu-amsterdam
python3 scripts/glamsterdam/run-client.py --client geth --fork osaka --output build/geth-osaka
python3 scripts/glamsterdam/run-client.py --client besu --fork osaka --output build/besu-osaka
```

Each output directory must be new. The harness pins client image digests, creates an isolated
chain (ID 1337, no peers, RPC ports bound to loopback), produces blocks using the authenticated
Engine API, runs `:core:glamsterdamTest`, and removes its container and temporary JWT secret.
It retains the exact genesis, image, client/producer logs and built payloads. Gradle writes
named JUnit results in `core/build/test-results/glamsterdamTest`. A missing client, rejected
payload or failed test fails the run. These tests are explicit: the normal `test` task does
not silently attempt a connection to an external network.

The Amsterdam configuration activates Glamsterdam at genesis and does **not** activate Bogota.
The Osaka control removes Amsterdam activation. System contract bytecode is taken from the
pinned Geth v1.17.11 developer genesis (including the EIP-8282 builder registry contracts),
with the request queues initialized to the excess-inhibitor value. This is a synthetic SDK
test network, not a mainnet consensus configuration or a consensus-client conformance suite.
The public test key is the existing `SampleKeys` fixture; it must never hold real funds.

The tests exercise default and explicit-gas transfers, new/existing recipients, zero value,
calldata mixes, contract creation, storage writes with EIP-2930 access lists, lightweight header RPCs,
EIP-1898 BAL references, header decoding,
EIP-7708 logs and existing SHA-256 precompile calls. Post-fork tests decode client-produced
BAL RLP, re-encode it byte-for-byte and compare its Keccak commitment with the block header.
Besu's public `eth_getBlockAccessList` JSON is independently compared with that payload.
Geth v1.17.11 does not expose that public method: its `-32601` is checked explicitly, and its
Engine payload supplies independent RLP evidence. Pre-fork Besu error handling is checked
separately. Unit tests cover pruned history, malformed data and unsigned numeric boundaries.

The pinned schema is execution-apis `ea956d3f4e433b6896d5d7b23fd0e6f96aef424c`;
EIP-7928 is pinned to EIPs `b9754cca306b4e6bd6e6b4040d4514964cea5f9b`.
The Python Engine driver is test infrastructure, not a new Web3j Engine API binding.
