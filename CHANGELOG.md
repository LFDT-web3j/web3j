# Change Log

All notable changes to this project will be documented in this file.
See [Conventional Commits](https://conventionalcommits.org) for commit guidelines.

# 6.2.0 (Upcoming)

### BREAKING CHANGES

- Default `Transfer.sendFunds` now requires node gas estimation. Estimation failures are returned without broadcasting a transaction. Explicit gas-price/gas-limit overloads remain available; 21,000 is not a universal gas limit for new recipients after Glamsterdam. Pass a null gas limit to `Transfer.sendFundsEIP1559` to estimate using its EIP-1559 fee caps; non-null limits remain unchanged. [#2343](https://github.com/LFDT-web3j/web3j/pull/2343)
- Instance receipt helpers return only the loaded contract's events, excluding EIP-7708 native ETH logs and other emitters. A missing contract address now fails with a clear `IllegalStateException`. Regenerate wrappers to use `get…Events(receipt, contractAddress)` for token-specific static extraction. Existing static helpers retain their all-emitter behavior. [#2343](https://github.com/LFDT-web3j/web3j/pull/2343)

### Features

- Add EIP-7928 block access list models, canonical RLP encoding/decoding, Keccak commitment verification and typed `eth_getBlockAccessList` requests/responses. This builds on the header fields contributed in [#2314](https://github.com/LFDT-web3j/web3j/pull/2314). [#2343](https://github.com/LFDT-web3j/web3j/pull/2343)
- Add `ethGetHeaderByHash` and `ethGetHeaderByNumber`, plus typed EIP-1898 BAL block references with optional canonicality requirements. [#2343](https://github.com/LFDT-web3j/web3j/pull/2343)
- Generate address-filtered static receipt-event overloads and add reproducible Geth/Besu compatibility checks before and after Glamsterdam. [#2343](https://github.com/LFDT-web3j/web3j/pull/2343)
- Make `Web3jService` AutoCloseable and provide default `close()` on `Web3j`. [#2266](https://github.com/LFDT-web3j/web3j/pull/2266)

### Bug Fixes

- Fix integration test issues on Docker Engine 29 by upgrading Testcontainers to 1.21.4 and correcting `-Pintegration-tests=false` to properly disable tests. [#2327](https://github.com/LFDT-web3j/web3j/pull/2327)
- `HSMHTTPRequestProcessor` now throws `ClientConnectionException` when the HSM cannot be reached or returns an empty response, and `TxHSMSignService` rejects a missing signature, instead of returning an unsigned transaction or throwing `NullPointerException`. [#2333](https://github.com/LFDT-web3j/web3j/issues/2333)

### Migration notes

- Java 21 or newer is required. See the [6.2.0 migration guidance](README.md#glamsterdam-transaction-and-event-migration) and [BAL usage](README.md#block-access-lists-eip-7928).

### Compatibility

- The application SDK is tested against pinned Geth 1.17.11 and Besu 26.11.3 under Amsterdam and pre-fork Osaka configurations. Public BAL retrieval is supported by the tested Besu version; Geth 1.17.11 returns `-32601` for that endpoint. Both clients supply independent BAL payload/header evidence and pass the header/transaction acceptance checks.
- Compatibility follows the pinned specifications documented in the [acceptance harness](scripts/glamsterdam/README.md). Consensus, validator and builder operations remain node responsibilities; the Engine API driver is test infrastructure.

### Maintenance

- Move George Tebrean from Active Maintainers to Emeritus Maintainers. [#2341](https://github.com/LFDT-web3j/web3j/pull/2341)

# [6.1.0](https://github.com/LFDT-web3j/web3j/releases/tag/v6.1.0) (2026-10-23)

### Bug Fixes

- Fix maxPriorityFeePerGas exceeding maxFeePerGas in DynamicEIP1559GasProvider [#2264](https://github.com/LFDT-web3j/web3j/pull/2264)
- Fix nested array type strings (static/dynamic combinations) and multidimensional dynamic array decoding [#2287](https://github.com/LFDT-web3j/web3j/pull/2287)
- Replaced `printStackTrace()` with SLF4J warning logging in `StructuredDataEncoder`, preserving existing fallback behavior [#2324](https://github.com/LFDT-web3j/web3j/pull/2324)
- Contain compromised eMudhra issuer paths in CI-[#2325](https://github.com/LFDT-web3j/web3j/pull/2325)

### Features

- Add `slotNumber`, `blockAccessListHash`, and `requestsHash` to block responses [#2314](https://github.com/LFDT-web3j/web3j/pull/2314)
- Add `CappedDynamicEIP1559GasProvider` to enforce an upper bound on EIP-1559 gas fees [#2306](https://github.com/LFDT-web3j/web3j/pull/2306)
- Bump tuweni to 2.8.0 [#2308](https://github.com/LFDT-web3j/web3j/pull/2308)
- Dependency update jackson, bouncycastle[#2303](https://github.com/LFDT-web3j/web3j/pull/2303)
- Bump various dependencies (Jackson, Bouncy Castle, OkHttp, Logback, etc.) [#2322](https://github.com/LFDT-web3j/web3j/pull/2322)
- cache type bit-width parsing in TypeDecoder.getTypeLength[#2280](https://github.com/LFDT-web3j/web3j/pull/2280)

### BREAKING CHANGES


# [6.0.0](https://github.com/LFDT-web3j/web3j/releases/tag/v6.0.0) (2026-06-29)

### Bug Fixes

- Fix shutdown hook accumulation in Async.defaultExecutorService() — hooks are now removed when executor is explicitly shut down [#2265](https://github.com/LFDT-web3j/web3j/pull/2265)
- Fix dynamic array decoding in generated wrappers for struct types [#2272](https://github.com/LFDT-web3j/web3j/pull/2272)
- Fix incorrect casting for array types in generated contract wrappers [#2274](https://github.com/LFDT-web3j/web3j/pull/2274)
- Fix NullPointerException when deriving child keys from public-only Bip32ECKeyPair [#2284](https://github.com/LFDT-web3j/web3j/pull/2284)
- Fix Utf8String encoding + dynamic array for non-ASCII characters [#2289](https://github.com/LFDT-web3j/web3j/pull/2289)
- Fix pass accessList to parent in Transaction7702 constructor [#2292](https://github.com/LFDT-web3j/web3j/pull/2292)
- Fix Transaction serialization failure when fee fields are null [#2293](https://github.com/LFDT-web3j/web3j/pull/2293)
- Fix stale EIP-7691 blob base-fee update fraction [#2300](https://github.com/LFDT-web3j/web3j/pull/2300)
- Fix integration-tests: remove unstable legacy Sonatype repositories [#2304](https://github.com/LFDT-web3j/web3j/pull/2304)
- Fix codegen for struct array parameters defined in interfaces [#2307](https://github.com/LFDT-web3j/web3j/pull/2307)

### Features

- Add signTypedData address recovery test [#2260](https://github.com/LFDT-web3j/web3j/pull/2260)
- Add support for EIP-7594 blob transaction wrapper [#2263](https://github.com/LFDT-web3j/web3j/pull/2263)
- Add http code to the ClientConnectionException [#2295](https://github.com/LFDT-web3j/web3j/pull/2295)
- Full EIP-7594 tx and Kzg cell proof generation [#2296](https://github.com/LFDT-web3j/web3j/pull/2296)
- Added Agent and skills files [#2298](https://github.com/LFDT-web3j/web3j/pull/2298)
- Add EIP-7702 authorization signing and recovery [#2299](https://github.com/LFDT-web3j/web3j/pull/2299)
- Add `eth_blobBaseFee` RPC (EIP-7918 / Fusaka-correct blob base fee) [#2300](https://github.com/LFDT-web3j/web3j/pull/2300)
- Adds context7 json file [#2301](https://github.com/LFDT-web3j/web3j/pull/2301)
- Bump snapshot version to 6.0.0 [#2302](https://github.com/LFDT-web3j/web3j/pull/2302)
- Add support for txpool_contentFrom JSON-RPC method to query transaction pool by address [#2262](https://github.com/LFDT-web3j/web3j/pull/2262)
- Add support for txpool_inspect JSON-RPC method [#2262](https://github.com/LFDT-web3j/web3j/pull/2262)

### BREAKING CHANGES

-

# [5.0.3](https://github.com/LFDT-web3j/web3j/releases/tag/v5.0.3) (2026-06-01)

### Bug Fixes

- Fix Async executor lifecycle to support safe shutdown and reuse [#2244](https://github.com/LFDT-web3j/web3j/pull/2285)
- Fix Async executor lifecycle to safely recreate executor after shutdown and prevent RejectedExecutionException [#2255](https://github.com/LFDT-web3j/web3j/pull/2255)
- Replace raw usage of EthLog.LogResult with parameterized type to improve type safety [#2252](https://github.com/LFDT-web3j/web3j/pull/2255)

### Features

- route resolve() through the Universal Resolver (ENSv2 readiness) [#2283](https://github.com/LFDT-web3j/web3j/pull/2283)

### BREAKING CHANGES

- Update to Jackson 3.1.0 [#2285](https://github.com/LFDT-web3j/web3j/pull/2285)

# [5.0.2](https://github.com/LFDT-web3j/web3j/releases/tag/v5.0.2) (2026-01-21)

### Bug Fixes

- Fix failing integration tests [#2248](https://github.com/LFDT-web3j/web3j/pull/2248)
- Fix 4844 transaction serialized with access list [#2205](https://github.com/LFDT-web3j/web3j/pull/2205)
- fix NPE when encoding transaction with null data [#2237](https://github.com/LFDT-web3j/web3j/pull/2237)
- fix encoding for non-ASCII chars. [#1741](https://github.com/LFDT-web3j/web3j/issues/1741)

### Features

- Add EIP-7702 authorization list support to Transaction [#2246](https://github.com/LFDT-web3j/web3j/pull/2246)

### BREAKING CHANGES

- bump to snapshot version 5.0.2 [#2231](https://github.com/LFDT-web3j/web3j/pull/2231)
- Update to gradle 9 [#2249](https://github.com/LFDT-web3j/web3j/pull/2249)

# [5.0.1](https://github.com/LFDT-web3j/web3j/releases/tag/v5.0.1) (2025-09-23)

### Bug Fixes

- fix multidimensional array encoding [#1912](https://github.com/LFDT-web3j/web3j/issues/1912)

### Features

- bump snapshot version to 4.14.1 [#2176](https://github.com/hyperledger-web3j/web3j/pull/2176)
- add encoding/decoding for EIP-7702 transactions [#2178](https://github.com/LFDT-web3j/web3j/pull/2178)
- add @javax.annotation.Generated to generated java classes [#2081](https://github.com/LFDT-web3j/web3j/issues/2081)
- add support for Account Abstraction EIP-4337 transactions [#2187](https://github.com/LFDT-web3j/web3j/pull/2187)
- fix missing weiValue in transaction when estimating gas for payable function [#1268](https://github.com/LFDT-web3j/web3j/issues/1268)

### BREAKING CHANGES

-

# [4.14.0](https://github.com/LFDT-web3j/web3j/releases/tag/v4.14.0) (2025-04-09)

### Bug Fixes

- update copyright year to 2025 [#2152](https://github.com/LFDT-web3j/web3j/pull/2152)
- fix: ENS CCIP Read improvements [#2164](https://github.com/LFDT-web3j/web3j/pull/2164)

### Features

- bump snapshot version to 4.13.1 [#2160](https://github.com/hyperledger-web3j/web3j/pull/2160)
- Upgrade to https://github.com/Consensys/tuweni/releases/tag/v2.7.0 [#2170](https://github.com/LFDT-web3j/web3j/pull/2170)
- Add support for code generation of custom error type introduced with `solidity v0.8.4` [#2173](https://github.com/LFDT-web3j/web3j/pull/2173)

### BREAKING CHANGES

- Upgrade to Java 21 and Besu 25.2.1 [#2165](https://github.com/LFDT-web3j/web3j/pull/2165)

# [4.13.0](https://github.com/hyperledger-web3j/web3j/releases/tag/v4.13.0) (2025-03-05)

### Bug Fixes

- fix Transaction.getChainId when v=27 must return null [#2133](https://github.com/hyperledger-web3j/web3j/pull/2133)
- Fix android scripts [#2138](https://github.com/hyperledger-web3j/web3j/pull/2138)
- fixed subscription id conflict [#2127](https://github.com/hyperledger/web3j/pull/2127)
- Fix pipeline by disabling failing integration tests [#2159](https://github.com/hyperledger-web3j/web3j/pull/2159)

### Features

- bump snapshot version to 4.12.4 [#2132](https://github.com/hyperledger-web3j/web3j/pull/2132)
- ENS - Label Hash function added [#2140](https://github.com/hyperledger-web3j/web3j/pull/2140)
- Added Dynamic gas providers [#2142](https://github.com/hyperledger-web3j/web3j/pull/2142)
- Added Linea RPC APIs [#2150](https://github.com/hyperledger-web3j/web3j/pull/2150)

### BREAKING CHANGES

-

# [4.12.3](https://github.com/hyperledger-web3j/web3j/releases/tag/v4.12.3) (2024-12-17)

### Bug Fixes

- fixed several code issues found by sonar [#2113](https://github.com/hyperledger/web3j/pull/2113)
- update GitHub actions versions [#2114](https://github.com/hyperledger/web3j/pull/2114)
- fixed request parsing exception handling [#2120](https://github.com/hyperledger/web3j/pull/2120)
- fixed subscription object leaking after disconnect [#2121](https://github.com/hyperledger/web3j/pull/2121)

### Features

- bump snapshot version to 4.12.3 [#2101](https://github.com/hyperledger/web3j/pull/2101)
- Add HSM kms implementation [#2105](https://github.com/hyperledger/web3j/pull/2105)
- Added support for Holesky [#2111](https://github.com/hyperledger/web3j/pull/2111)
- Advance ENS features and metadata retrieval [#2116](https://github.com/hyperledger/web3j/pull/2116)

### BREAKING CHANGES

- Change organization name [#2131](https://github.com/hyperledger-web3j/web3j/pull/2131)

# [4.12.2](https://github.com/hyperledger/web3j/releases/tag/v4.12.2) (2024-09-18)

### Bug Fixes

-

### Features

- bump snapshot version to 4.12.2 [#2093](https://github.com/hyperledger/web3j/pull/2093)
- Adds Support for Linea ENS [#2094](https://github.com/hyperledger/web3j/pull/2094)
- Upgrade jc-kzg-4844 to 2.0.0 [#2095](https://github.com/hyperledger/web3j/pull/2095)

### BREAKING CHANGES

-

# [4.12.1](https://github.com/hyperledger/web3j/releases/tag/v4.12.1) (2024-08-14)

### Bug Fixes

- Bug fix for Int256 decode range [#2070](https://github.com/hyperledger/web3j/pull/2070)
- Bug fix for BytesType.bytes32PaddedLength [#2089](https://github.com/hyperledger/web3j/pull/2089)
- Bug fix for FastRawTransactionManager.resetNonce [#2084](https://github.com/hyperledger/web3j/pull/2084)
- Fix licence type [#2090](https://github.com/hyperledger/web3j/pull/2090)

### Features

- bump snapshot version to 4.12.1 [#2058](https://github.com/hyperledger/web3j/pull/2058)
- Update maintainer requirements status [#2064](https://github.com/hyperledger/web3j/pull/2064)
- Add struct support in java without the need of having a corresponding Java class [#2076](https://github.com/hyperledger/web3j/pull/2076)

### BREAKING CHANGES

-

# [4.12.0](https://github.com/hyperledger/web3j/releases/tag/v4.12.0) (2024-05-23)

### Bug Fixes

-

### Features

- bump snapshot version to 4.11.4 [#2049](https://github.com/web3j/web3j/pull/2049)
- Fixed DefaultFunctionEncoder calculating offset for nested StaticArray [#2054](https://github.com/web3j/web3j/pull/2054)

### BREAKING CHANGES

- Upgrade gradle to 8.7 and remove Consensys Repo dependency [#2057](https://github.com/hyperledger/web3j/pull/2057)

# [4.11.3](https://github.com/hyperledger/web3j/releases/tag/v4.11.3) (2024-05-01)

### Bug Fixes

- Fix for test wrappers generation [#2025](https://github.com/web3j/web3j/pull/2025)
- Fix Snapshot release secrets [#2031](https://github.com/hyperledger/web3j/pull/2031)
- Fix Sign method [#2033](https://github.com/hyperledger/web3j/pull/2033)
- Revert 2031 and 2033 [#2034](https://github.com/hyperledger/web3j/pull/2034)
- Web3j release fix [#2037](https://github.com/hyperledger/web3j/pull/2037)
- Fix encodePacked DynamicBytes [2042](https://github.com/hyperledger/web3j/pull/2042)
- Repo owner changed [#2048](https://github.com/hyperledger/web3j/pull/2048)

### Features

- Bump snapshot version to 4.11.3 [#2024](https://github.com/web3j/web3j/pull/2024)

### BREAKING CHANGES

- Rename default master branch to main. [#2029](https://github.com/hyperledger/web3j/pull/2029)

# [4.11.2](https://github.com/web3j/web3j/releases/tag/v4.11.2) (2024-03-27)

### Bug Fixes

- Bug fix for large binary with unlink libraries codegen [#2016](https://github.com/web3j/web3j/pull/2016)
- Fix contract wrapper generation [#2017](https://github.com/web3j/web3j/pull/2017)
- Fix for test java wrappers with duplicate name [#2020](https://github.com/web3j/web3j/pull/2020)

### Features

- Changelog entry and PR template edited [#2021](https://github.com/web3j/web3j/pull/2021)
- bump snapshot version to 4.11.2 [#2015](https://github.com/web3j/web3j/pull/2015)
- Enrich generateBothCallAndSend feature in TruffleJsonFunctionWrapperGenerator [#1986](https://github.com/web3j/web3j/pull/1986)

### BREAKING CHANGES

-

# [4.11.1](https://github.com/web3j/web3j/releases/tag/v4.11.1) (2024-03-14)

### Bug Fixes

- fix versionedHashes to blobVersionedHashes [#2009](https://github.com/web3j/web3j/pull/2009)
- Fix typos [#2010](https://github.com/web3j/web3j/pull/2010)

### Features

- **EIP-4844:** Calculate baseFeePerBlobGas value and other EIP4844 changes [#2006](https://github.com/web3j/web3j/pull/2006)
- **EIP-4788:** add parentBeaconBlockRoot field [#2007](https://github.com/web3j/web3j/pull/2007)
- Add function to link binary with reference libraries in wrappers contract deployment [#1988](https://github.com/web3j/web3j/pull/1988)
- Added files for repo migration [#2011](https://github.com/web3j/web3j/pull/2011)

### BREAKING CHANGES

- NIL

# [4.11.0](https://github.com/web3j/web3j/compare/v4.10.3...v4.11.0) (2024-02-14)

### Bug Fixes

- **Integration Tests:** Fixed all the failing and skipped Integration tests specially Besu privacy tests [#1958](https://github.com/web3j/web3j/pull/1958)
- Fixed Dynamic Arrays encoder [#1961](https://github.com/web3j/web3j/pull/1961)
- Fixed dynamic arrays decoder [#1974](https://github.com/web3j/web3j/pull/1974)
- Fixed generateJavaFiles ArrayInStruct [#1962](https://github.com/web3j/web3j/pull/1962)
- Fixed encoding of structs without members [#1968](https://github.com/web3j/web3j/pull/1968)
- Fixed java reserved words codegen errors [#1975](https://github.com/web3j/web3j/pull/1975)

### Features

- **EIP-4844:** Added Support for sending EIP-4844 Blob Transactions [#2000](https://github.com/web3j/web3j/pull/2000)
- Added yParity for Geth compatibility [#1959](https://github.com/web3j/web3j/pull/1959)
- Sepolia network added [#1971](https://github.com/web3j/web3j/pull/1971)
- Adding support for EIP1559 Private Transactions [#1980](https://github.com/web3j/web3j/pull/1980)
- Add AccessList to 1559 transaction rlp encoding [#1992](https://github.com/web3j/web3j/pull/1992)

### BREAKING CHANGES

- NIL
