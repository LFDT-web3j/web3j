Web3j: Web3 Java Ethereum Dapp API
==================================

[![Documentation Status](https://readthedocs.org/projects/web3j-docs/badge/?version=latest)](https://docs.web3j.io)
[![build status](https://github.com/web3j/web3j/actions/workflows/build.yml/badge.svg)](https://github.com/web3j/web3j/actions/workflows/build.yml)
[![codecov](https://codecov.io/gh/LFDT-web3j/web3j/branch/main/graph/badge.svg?token=a4G9ITI6CU)](https://codecov.io/gh/web3j/web3j)
[![Discord](https://img.shields.io/discord/779382027614158919?label=discord)](https://discord.gg/A9UXfPF2tS)
[![Gurubase](https://img.shields.io/badge/Gurubase-Ask%20Web3j%20Guru-006BFF)](https://gurubase.io/g/web3j)


Web3j is a lightweight, highly modular, reactive, type safe Java and
Android library for working with Smart Contracts and integrating with
clients (nodes) on the Ethereum network:

![image](https://github.com/LFDT-web3j/web3j-docs/blob/main/docs/img/web3j_network.png)

This allows you to work with the [Ethereum](https://www.ethereum.org/)
blockchain, without the additional overhead of having to write your own
integration code for the platform.

The [Java and the Blockchain](https://www.youtube.com/watch?v=ea3miXs_P6Y) talk provides
an overview of blockchain, Ethereum and Web3j.

NEW! Get involved!
--------
Since Web3J moved under Hyperledger we started to do Web3J Contributors calls every 2 weeks!
Subscribe to our community page and to see check our call schedule.
Your contribution matters!
- [Community Link](https://lists.hyperledger.org/g/web3j) - Check our last updates! 
- [Calendar Invite](https://lists.hyperledger.org/g/web3j/ics/invite.ics?repeatid=57401) - Add the contributor call to your calendar!

Features
--------

-   Complete implementation of Ethereum's
    [JSON-RPC](https://ethereum.org/en/developers/docs/apis/json-rpc/) client
    API over HTTP and IPC
-   Ethereum wallet support
-   Auto-generation of Java smart contract wrappers to create, deploy,
    transact with and call smart contracts from native Java code
    ([Solidity](http://solidity.readthedocs.io/en/latest/using-the-compiler.html#using-the-commandline-compiler)
    and
    [Truffle](https://github.com/trufflesuite/truffle-contract-schema)
    definition formats supported)
-   Reactive-functional API for working with filters
-   [Ethereum Name Service (ENS)](https://ens.domains/) support
-   Support for Parity's
    [Personal](https://github.com/paritytech/parity/wiki/JSONRPC-personal-module),
    and Geth's
    [Personal](https://github.com/ethereum/go-ethereum/wiki/Management-APIs#personal)
    client APIs
-   Support for [Alchemy](https://docs.alchemyapi.io/alchemy/guides/getting-started#web-3-j) and [Infura](https://infura.io/), so you don't have to run
    an Ethereum client yourself
-   Comprehensive integration tests demonstrating a number of the above
    scenarios
-   Command line tools
-   Android compatible
-   Support for JP Morgan's Quorum via
    [web3j-quorum](https://github.com/web3j/quorum)
-   Support for [EEA Privacy features as described in EEA
    documentation](https://entethalliance.org/technical-documents/) and
    implemented in [Hyperledger
    Besu](https://besu.hyperledger.org/private-networks/reference/api#eea-methods).

It has five runtime dependencies:

-   [RxJava](https://github.com/ReactiveX/RxJava) for its
    reactive-functional API
-   [OKHttp](https://square.github.io/okhttp/)
    for HTTP connections
-   [Jackson Core](https://github.com/FasterXML/jackson-core) for fast
    JSON serialisation/deserialization
-   [Bouncy Castle](https://www.bouncycastle.org/) for
    crypto
-   [Jnr-unixsocket](https://github.com/jnr/jnr-unixsocket) for \*nix
    IPC (not available on Android)
-   [Java-WebSocket](https://github.com/TooTallNate/Java-WebSocket)

It also uses [JavaPoet](https://github.com/square/javapoet) for
generating smart contract wrappers.

QuickStart
---------
The simplest way to start your journey with Web3j is to create a project.
We provide this functionality using the [Web3j CLI](http://docs.web3j.io/latest/command_line_tools/). This latter can be installed as follows:

For Unix:

```shell script
installer=$(mktemp) &&
curl --disable --proto '=https' --proto-redir '=https' --fail --show-error --silent --location https://get.web3j.io -o "$installer" &&
bash "$installer" && rm -f "$installer" && source ~/.web3j/source.sh
```

For Windows, in Powershell:

```shell script
Set-ExecutionPolicy Bypass -Scope Process -Force; iex ((New-Object System.Net.WebClient).DownloadString('https://raw.githubusercontent.com/hyperledger/web3j-installer/main/installer.ps1'))
```

Create a new project by running:

```shell script
$ web3j new 
```

Or use our [Maven](https://github.com/web3j/web3j-maven-plugin) or 
[Gradle](https://github.com/web3j/web3j-gradle-plugin) plugins to 
generate java files from Solidity contracts.


#### Please head to the [Web3j Documentation](https://docs.web3j.io) for further instructions on using Web3j.

Maven
-----

The Java examples below target the **upcoming 6.2.0 release**. These coordinates
are not yet published; 6.1.0 remains the published Java release. Check the
[release page](https://github.com/LFDT-web3j/web3j/releases) for availability.
See the [6.2.0 changelog](CHANGELOG.md#620-upcoming) and
[migration guidance](#glamsterdam-transaction-and-event-migration) before upgrading.

Java:

```xml
<dependency>
  <groupId>org.web3j</groupId>
  <artifactId>core</artifactId>
  <version>6.2.0</version>
</dependency>
```

**Note:** The Web3j Java binaries are compiled using Java 21. Java 21 or a more recent version is required to use Web3j
 as a dependency.

Android:

```xml
<dependency>
  <groupId>org.web3j</groupId>
  <artifactId>core</artifactId>
  <version>4.12.3-android</version>
</dependency>
```

Gradle
------

Java:

```groovy
implementation ('org.web3j:core:6.2.0')
```

Android:

```groovy
implementation ('org.web3j:core:4.12.3-android')
```

Block access lists (EIP-7928)
---------------------------

Web3j 6.2.0 adds `eth_getBlockAccessList`, immutable BAL models and canonical
RLP encoding/decoding. These additions are part of the upcoming release and
require a node/provider implementing the relevant public RPC methods.

| Validated client | Transaction and header acceptance | Public BAL retrieval |
| --- | --- | --- |
| Geth 1.17.11 | Passed before and after the fork | Endpoint unavailable (`-32601`) |
| Besu 26.11.3 | Passed before and after the fork | JSON result verified against BAL RLP and the header |

Both clients provide independent payload/header evidence for the BAL codec.
The Engine API driver used to obtain test payloads is test infrastructure; this
release adds application-facing public RPC bindings. Node/provider support
must be checked before using a new method.

`BlockAccessList` and `BlockAccessListCodec` are in `org.web3j.crypto`;
`EthGetBlockAccessList` is in `org.web3j.protocol.core.methods.response`.
Retrieve by a `DefaultBlockParameter` (number or tag), or by a string containing
a block hash, hex block number or tag. The `BlockReference` overload accepts
EIP-1898 objects, such as `BlockReference.byHash(hash, true)` to require a canonical
block, or `BlockReference.byNumber(number)`. RPC errors preserve server rejection
of missing or noncanonical references.

`ethGetHeaderByHash` and `ethGetHeaderByNumber` retrieve a lightweight header on
nodes that expose those methods. They return `EthBlock`, with header fields in
`getBlock()` and body fields (transactions, withdrawals and uncles) absent.
Unknown headers and the `pending` header return null; pruned history errors remain
available through `getError()`. Optional fork fields are absent before activation.

For header verification, retrieve the header first and request its BAL by hash
so both responses refer to the same block:

```java
EthBlock blockResponse =
        web3j.ethGetBlockByNumber(DefaultBlockParameterName.FINALIZED, false).send();
if (blockResponse.hasError()) {
    throw new IllegalStateException(blockResponse.getError().getMessage());
}
EthBlock.Block block = blockResponse.getBlock();
if (block == null) {
    throw new IllegalStateException("Block unavailable");
}
EthGetBlockAccessList response = web3j.ethGetBlockAccessList(block.getHash()).send();
if (response.hasError()) {
    throw new IllegalStateException(response.getError().getMessage());
}
BlockAccessList bal = response.getBlockAccessList()
        .orElseThrow(() -> new IllegalStateException("BAL unavailable"));
byte[] rlp = BlockAccessListCodec.encode(bal);
BlockAccessList decoded = BlockAccessListCodec.decode(rlp);
if (block.getBlockAccessListHash() == null
        || !BlockAccessListCodec.matchesHash(decoded, block.getBlockAccessListHash())) {
    throw new IllegalStateException("BAL does not match the header commitment");
}
```

An empty JSON array is a present, empty BAL. A null result means an unknown block
or the pending tag. RPC errors remain available through `getError()`, including
`-32001` for pre-fork blocks and `4444` for pruned BAL history.

Malformed or noncanonical BAL results throw an unchecked
`tools.jackson.databind.exc.MismatchedInputException` from `send()` instead of
returning a response with `hasError()`. Catch `tools.jackson.core.JacksonException`
separately from `IOException` for local JSON decoding failures. Missing or null
account-level lists are treated as empty; scalar fields and nonempty written-slot
change lists remain required. Always verify the BAL against its header commitment.

The models preserve all unsigned values: indices use `long`, while storage keys,
storage values, balances and nonces use `BigInteger`. Addresses and code are
0x-prefixed hex strings. Lists are immutable and must already be in canonical
order; constructors reject duplicates and invalid widths rather than sorting or
truncating data. RLP uses minimal unsigned integers, including storage keys and
values that JSON-RPC represents as padded 32-byte strings or shorter hex quantities
(1 to 64 hex digits).

The codec validates representation and ordering. It does not validate execution
semantics, indices against the transaction count, or the BAL item limit against
block gas. Matching a hash only proves agreement with the supplied header.
Independent Geth and Besu payload/header fixtures are included in the unit suite;
the dedicated live-client workflow also exercises RPC interoperability and gas behavior.

Upgrade scope follows [Forkcast](https://forkcast.org/upgrade/glamsterdam/).
The implementation baseline is
[EIP-7928 at b9754cc](https://github.com/ethereum/EIPs/blob/b9754cca306b4e6bd6e6b4040d4514964cea5f9b/EIPS/eip-7928.md)
and [execution-apis at ea956d3](https://github.com/ethereum/execution-apis/blob/ea956d3f4e433b6896d5d7b23fd0e6f96aef424c/src/eth/block.yaml).
The codec tests include a hand-derived RLP fixture using inputs from
[execution-specs at 1689800](https://github.com/ethereum/execution-specs/blob/16898000911c1e3caa57be08509536c10ae92d3e/packages/testing/src/execution_testing/test_types/tests/test_block_access_list_serialization.py).

Build instructions
------------------

Web3j includes integration tests for running against a live Ethereum
client. If you do not have a client running, you can exclude their
execution as per the below instructions.

To run a full build (excluding integration tests):

``` {.sourceCode .bash}
$ ./gradlew check
```

To run the integration tests, you will need to set up these variables in order to pull the Docker 
images from the Docker Hub registry:

- `registry.username`
- `registry.password`

Then run the following command:

``` {.sourceCode .bash}
$ ./gradlew -Pintegration-tests=true :integration-tests:test
```

If you do not want the integration test to run:

``` {.sourceCode .bash}
$ ./gradlew -Pintegration-tests=false :test
```

Check the [Docker client API](https://github.com/docker-java/docker-java/blob/master/docs/getting_started.md#instantiating-a-dockerclientconfig)
for more information on configuration options.


Projects using Web3j
------------------

<a href="https://alphawallet.com/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/alphawallet-dark.svg">
    <img alt="Alphawallet logo" src="static-imgs/alphawallet-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://linea.build">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/linea-dark.svg">
    <img alt="Linea logo" src="static-imgs/linea-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://consensys.io/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/consensys-dark.svg">
    <img alt="ConsenSys logo" src="static-imgs/consensys-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://ens.domains">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/ens-dark.svg">
    <img alt="ENS logo" src="static-imgs/ens-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://github.com/hyperledger/besu">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/hyperledger-besu-dark.svg">
    <img alt="Hyperledger Besu logo" src="static-imgs/hyperledger-besu-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://web3auth.io">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/web3auth_dark.svg">
    <img alt="Web3Auth logo" src="static-imgs/web3auth_light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://hedera.com">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/hedera-dark.svg">
    <img alt="Hedera logo" src="static-imgs/hedera-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://celo.org">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/celo-dark.svg">
    <img alt="Celo logo" src="static-imgs/celo-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://explorer.walletconnect.com/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/walletconnect-dark.svg">
    <img alt="WalletConnect logo" src="static-imgs/walletconnect-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://argent.xyz">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/argent-dark.svg">
    <img alt="Argent logo" src="static-imgs/argent-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://unstoppabledomains.com">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/unstoppable_domains-dark.svg">
    <img alt="Unstoppable Domains logo" src="static-imgs/unstoppable_domains-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://www.fnality.org/home">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/fnality-dark.svg">
    <img alt="Fnality logo" src="static-imgs/fnality-light.svg" width="auto" height="50">
  </picture>
</a>

<a href="https://zksync.io/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="static-imgs/zksync-dark.svg">
    <img alt="zksync logo" src="static-imgs/zksync-light.svg" width="auto" height="50">
  </picture>
</a>

Commercial support and training
-------------------------------

Commercial support and training is available from
[web3labs.com](https://www.web3labs.com/web3j-sdk).

License
------
Apache 2.0

### Glamsterdam transaction and event migration

In 6.2.0, default `Transfer.sendFunds` calls obtain a gas limit from `eth_estimateGas` using the
resolved recipient, sender, value and gas price. A value transfer to a new account can require
more than 21,000 gas after Glamsterdam. Estimation errors are surfaced without broadcasting;
the explicit gas-price/gas-limit overload continues to use the supplied limit. Providers must
support estimation for the default path. `Transfer.GAS_LIMIT` remains the historical 21,000
constant for source compatibility, not a universal recommendation.

For `Transfer.sendFundsEIP1559`, pass `null` as the gas limit to estimate with the
sender, resolved recipient, value, chain ID and both EIP-1559 fee caps. A non-null
gas limit, including `Transfer.GAS_LIMIT`, is used unchanged; callers should not
assume 21,000 is sufficient for a new recipient.

EIP-7708 native ETH transfer logs share the ERC-20 `Transfer` event signature. Instance receipt
helpers now decode logs only from the loaded contract address. Newly generated static
`get…Events(receipt, contractAddress)` overloads provide the same filter. Use that overload
when handling a specific token, or regenerate wrappers and pass its address. Existing static
`get…Events(receipt)` methods retain their all-emitter behavior for compatibility.
Instance helpers require a resolved contract address, even for an empty receipt;
a wrapper loaded with a null or blank address throws a clear `IllegalStateException`.

[Reproducible client acceptance tests](scripts/glamsterdam/README.md) cover pinned Geth and
Besu clients before and after the fork. Compatibility is assessed against the pinned schemas;
a supporting node performs protocol execution and consensus. See the release status above
for publication availability; the tests cover the documented specification baseline.
