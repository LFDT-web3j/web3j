/*
 * Copyright 2019 Web3 Labs Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
 * an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations under the License.
 */
package org.web3j.protocol.scenarios;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.web3j.crypto.BlockAccessListCodec;
import org.web3j.crypto.Hash;
import org.web3j.crypto.SampleKeys;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.BlockReference;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.*;
import org.web3j.protocol.http.HttpService;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.Transfer;
import org.web3j.tx.response.PollingTransactionReceiptProcessor;
import org.web3j.utils.Convert;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GlamsterdamCompatibilityTest {
    private Web3j web3j;
    private HttpService service;
    private String sender;
    private Transfer transfer;
    private boolean amsterdam;
    private static final String SYSTEM = "0xfffffffffffffffffffffffffffffffffffffffe";

    @BeforeAll
    void connectToIsolatedChain() throws Exception {
        String endpoint = System.getProperty("glamsterdam.rpc");
        java.net.URI uri = java.net.URI.create(endpoint);
        assertTrue(
                List.of("127.0.0.1", "localhost", "::1").contains(uri.getHost()),
                "Acceptance tests only send transactions to a local development chain");
        service = new HttpService(endpoint);
        web3j = Web3j.build(service);
        assertEquals(BigInteger.valueOf(1337), web3j.ethChainId().send().getChainId());
        amsterdam = System.getProperty("glamsterdam.fork").equals("amsterdam");
        sender = SampleKeys.ADDRESS;
        transfer =
                new Transfer(
                        web3j,
                        new RawTransactionManager(web3j, SampleKeys.CREDENTIALS, 1337L, 100, 100));
        System.out.println("Client: " + web3j.web3ClientVersion().send().getWeb3ClientVersion());
        System.out.println("Expected fork: " + System.getProperty("glamsterdam.fork"));
        var block =
                web3j.ethGetBlockByNumber(DefaultBlockParameterName.LATEST, false)
                        .send()
                        .getBlock();
        assertEquals(amsterdam, block.getBlockAccessListHash() != null);
    }

    @AfterAll
    void close() {
        if (web3j != null) web3j.shutdown();
    }

    @Test
    void defaultTransferFundsNewRecipientAcrossFork() throws Exception {
        String recipient = freshAddress();
        assertEquals(BigInteger.ZERO, balance(recipient));
        TransactionReceipt receipt =
                transfer.sendFunds(recipient, BigDecimal.ONE, Convert.Unit.WEI).send();
        assertTrue(receipt.isStatusOK());
        assertEquals(BigInteger.ONE, balance(recipient));
        if (amsterdam) assertTrue(receipt.getGasUsed().compareTo(Transfer.GAS_LIMIT) > 0);
        else assertEquals(Transfer.GAS_LIMIT, receipt.getGasUsed());
        assertTransferLog(receipt, recipient);
        System.out.println("New-recipient gas used: " + receipt.getGasUsed());
    }

    @Test
    void defaultTransferToExistingRecipientAndZeroValueControl() throws Exception {
        String recipient = freshAddress();
        transfer.sendFunds(recipient, BigDecimal.ONE, Convert.Unit.WEI).send();
        var receipt = transfer.sendFunds(recipient, BigDecimal.ONE, Convert.Unit.WEI).send();
        assertTrue(receipt.isStatusOK());
        assertEquals(BigInteger.TWO, balance(recipient));
        String zeroRecipient = freshAddress();
        var zero = transfer.sendFunds(zeroRecipient, BigDecimal.ZERO, Convert.Unit.WEI).send();
        assertTrue(zero.isStatusOK());
        assertEquals(BigInteger.ZERO, balance(zeroRecipient));
        assertTrue(
                zero.getLogs().stream()
                        .noneMatch(log -> SYSTEM.equalsIgnoreCase(log.getAddress())));
    }

    @Test
    void explicit21000ShowsNewRecipientFailureAfterFork() throws Exception {
        String recipient = freshAddress();
        BigInteger price = web3j.ethGasPrice().send().getGasPrice();
        if (amsterdam) {
            BigInteger nonce =
                    web3j.ethGetTransactionCount(sender, DefaultBlockParameterName.LATEST)
                            .send()
                            .getTransactionCount();
            TransactionReceipt failed =
                    transfer.sendFunds(
                                    recipient,
                                    BigDecimal.ONE,
                                    Convert.Unit.WEI,
                                    price,
                                    Transfer.GAS_LIMIT)
                            .send();
            assertFalse(failed.isStatusOK());
            assertEquals(
                    nonce.add(BigInteger.ONE),
                    web3j.ethGetTransactionCount(sender, DefaultBlockParameterName.LATEST)
                            .send()
                            .getTransactionCount());
            assertEquals(BigInteger.ZERO, balance(recipient));
        } else {
            assertTrue(
                    transfer.sendFunds(
                                    recipient,
                                    BigDecimal.ONE,
                                    Convert.Unit.WEI,
                                    price,
                                    Transfer.GAS_LIMIT)
                            .send()
                            .isStatusOK());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "00", "ff", "00ff00ff"})
    void estimatedCalldataTransactionIsAccepted(String bytes) throws Exception {
        String recipient = freshAddress();
        String data = "0x" + bytes.repeat(128);
        BigInteger price = web3j.ethGasPrice().send().getGasPrice();
        Transaction tx =
                new Transaction(sender, null, price, null, recipient, BigInteger.ZERO, data);
        var estimate = web3j.ethEstimateGas(tx).send();
        assertFalse(estimate.hasError(), () -> String.valueOf(estimate.getError()));
        var sent =
                new RawTransactionManager(web3j, SampleKeys.CREDENTIALS, 1337L)
                        .sendTransaction(
                                price, estimate.getAmountUsed(), recipient, data, BigInteger.ZERO);
        TransactionReceipt receipt = mined(sent);
        assertTrue(receipt.isStatusOK());
        assertTrue(receipt.getGasUsed().compareTo(estimate.getAmountUsed()) <= 0);
    }

    @Test
    void stateCreationAndAccessListEstimationRemainUsable() throws Exception {
        // Store calldata, then read the slot twice (warm accesses) and return their sum.
        String runtime = "600035600055600054600054015f5260205ff3";
        String size = String.format("%02x", runtime.length() / 2);
        String init = "0x60" + size + "600c60003960" + size + "6000f3" + runtime;
        BigInteger price = web3j.ethGasPrice().send().getGasPrice();
        var estimate =
                web3j.ethEstimateGas(
                                new Transaction(
                                        sender, null, price, null, null, BigInteger.ZERO, init))
                        .send();
        assertFalse(estimate.hasError());
        TransactionReceipt creation =
                mined(
                        new RawTransactionManager(web3j, SampleKeys.CREDENTIALS, 1337L)
                                .sendTransaction(
                                        price,
                                        estimate.getAmountUsed(),
                                        null,
                                        init,
                                        BigInteger.ZERO,
                                        true));
        assertTrue(creation.isStatusOK());
        String contract = creation.getContractAddress();
        String value = Numeric.toHexStringWithPrefixZeroPadded(BigInteger.valueOf(42), 64);
        Map<String, Object> call =
                Map.of(
                        "from",
                        sender,
                        "to",
                        contract,
                        "data",
                        value,
                        "gasPrice",
                        Numeric.encodeQuantity(price),
                        "value",
                        "0x1",
                        "accessList",
                        List.of(
                                Map.of(
                                        "address",
                                        contract,
                                        "storageKeys",
                                        List.of("0x" + "00".repeat(32)))));
        EthEstimateGas accessEstimate =
                new Request<>("eth_estimateGas", List.of(call), service, EthEstimateGas.class)
                        .send();
        assertFalse(accessEstimate.hasError());
        var raw =
                org.web3j.crypto.RawTransaction.createTransaction(
                        1337L,
                        web3j.ethGetTransactionCount(sender, DefaultBlockParameterName.PENDING)
                                .send()
                                .getTransactionCount(),
                        price,
                        accessEstimate.getAmountUsed(),
                        contract,
                        BigInteger.ONE,
                        value,
                        List.of(
                                new org.web3j.crypto.AccessListObject(
                                        contract, List.of("0x" + "00".repeat(32)))));
        EthSendTransaction sent =
                web3j.ethSendRawTransaction(
                                Numeric.toHexString(
                                        org.web3j.crypto.TransactionEncoder.signMessage(
                                                raw, SampleKeys.CREDENTIALS)))
                        .send();
        TransactionReceipt written = mined(sent);
        assertTrue(written.isStatusOK());
        assertEquals(BigInteger.ONE, balance(contract));
        var warmed =
                web3j.ethCall(
                                Transaction.createEthCallTransaction(sender, contract, value),
                                DefaultBlockParameterName.LATEST)
                        .send();
        assertFalse(warmed.hasError());
        assertEquals(BigInteger.valueOf(84), Numeric.toBigInt(warmed.getValue()));
        assertEquals(
                "0x" + "00".repeat(31) + "2a",
                web3j.ethGetStorageAt(contract, BigInteger.ZERO, DefaultBlockParameterName.LATEST)
                        .send()
                        .getData());
        // EIP-1559 payable call clears storage, exercising refund/accounting paths as well.
        String clear = "0x" + "00".repeat(32);
        var clearingEstimate =
                web3j.ethEstimateGas(
                                new Transaction(
                                        sender, null, price, null, contract, BigInteger.ONE, clear))
                        .send();
        assertFalse(clearingEstimate.hasError());
        BigInteger nonce =
                web3j.ethGetTransactionCount(sender, DefaultBlockParameterName.PENDING)
                        .send()
                        .getTransactionCount();
        var clearing =
                org.web3j.crypto.RawTransaction.createTransaction(
                        1337L,
                        nonce,
                        clearingEstimate.getAmountUsed(),
                        contract,
                        BigInteger.ONE,
                        clear,
                        price,
                        price.multiply(BigInteger.TWO));
        TransactionReceipt cleared =
                mined(
                        web3j.ethSendRawTransaction(
                                        Numeric.toHexString(
                                                org.web3j.crypto.TransactionEncoder.signMessage(
                                                        clearing, SampleKeys.CREDENTIALS)))
                                .send());
        assertTrue(cleared.isStatusOK());
        assertEquals(BigInteger.TWO, balance(contract));
        assertEquals(
                "0x" + "00".repeat(32),
                web3j.ethGetStorageAt(contract, BigInteger.ZERO, DefaultBlockParameterName.LATEST)
                        .send()
                        .getData());
        var block = web3j.ethGetBlockByHash(cleared.getBlockHash(), false).send().getBlock();
        assertTrue(cleared.getGasUsed().signum() > 0);
        assertTrue(cleared.getGasUsed().compareTo(clearingEstimate.getAmountUsed()) <= 0);
        assertTrue(block.getGasUsed().compareTo(block.getGasLimit()) <= 0);
        // Glamsterdam's block gas and cumulative receipt gas are different accounting measures.
    }

    @Test
    void headerFieldsDeserializeInBothTransactionShapes() throws Exception {
        String recipient = freshAddress();
        var receipt = transfer.sendFunds(recipient, BigDecimal.ONE, Convert.Unit.WEI).send();
        for (boolean full : new boolean[] {false, true}) {
            EthBlock.Block block =
                    web3j.ethGetBlockByHash(receipt.getBlockHash(), full).send().getBlock();
            assertEquals(receipt.getBlockHash(), block.getHash());
            assertEquals(amsterdam, block.getBlockAccessListHash() != null);
            assertEquals(amsterdam, block.getSlotNumber() != null);
            assertNotNull(block.getRequestsHash());
        }
    }

    @Test
    void lightweightHeadersMatchFullBlockAndPreserveNullResults() throws Exception {
        var receipt = transfer.sendFunds(freshAddress(), BigDecimal.ONE, Convert.Unit.WEI).send();
        var block = web3j.ethGetBlockByHash(receipt.getBlockHash(), false).send().getBlock();
        for (var request :
                List.of(
                        web3j.ethGetHeaderByHash(block.getHash()),
                        web3j.ethGetHeaderByNumber(
                                DefaultBlockParameter.valueOf(block.getNumber())))) {
            var response = request.send();
            assertFalse(
                    response.hasError(),
                    () -> response.hasError() ? response.getError().getMessage() : "");
            var header = response.getBlock();
            assertNotNull(header);
            assertEquals(block.getHash(), header.getHash());
            assertEquals(block.getNumber(), header.getNumber());
            assertEquals(block.getStateRoot(), header.getStateRoot());
            assertEquals(block.getTransactionsRoot(), header.getTransactionsRoot());
            assertEquals(block.getBlockAccessListHash(), header.getBlockAccessListHash());
            assertEquals(block.getSlotNumber(), header.getSlotNumber());
            assertEquals(block.getRequestsHash(), header.getRequestsHash());
            assertNull(header.getTransactions());
            assertNull(header.getWithdrawals());
        }
        for (var request :
                List.of(
                        web3j.ethGetHeaderByHash("0x" + "ff".repeat(32)),
                        web3j.ethGetHeaderByNumber(DefaultBlockParameterName.PENDING),
                        web3j.ethGetHeaderByNumber(
                                DefaultBlockParameter.valueOf(BigInteger.ONE.shiftLeft(48))))) {
            var response = request.send();
            assertFalse(response.hasError());
            assertNull(response.getBlock());
        }
    }

    @Test
    void blockAccessListRpcPreservesClientResultsAndHeaderCommitments() throws Exception {
        var receipt = transfer.sendFunds(freshAddress(), BigDecimal.ONE, Convert.Unit.WEI).send();
        var response = web3j.ethGetBlockAccessList(receipt.getBlockHash()).send();
        if (System.getProperty("glamsterdam.client").equals("geth")) {
            // Geth1.17.11 has no public BAL RPC; do not present this as live BAL acceptance.
            assertTrue(response.hasError());
            assertEquals(-32601, response.getError().getCode());
            return;
        }
        if (!amsterdam) {
            assertTrue(response.hasError());
            assertEquals(-32001, response.getError().getCode());
            return;
        }
        assertFalse(
                response.hasError(),
                () -> response.hasError() ? response.getError().getMessage() : "");
        var bal = response.getBlockAccessList().orElseThrow();
        assertFalse(bal.accounts().isEmpty());
        var header = web3j.ethGetBlockByHash(receipt.getBlockHash(), false).send().getBlock();
        assertTrue(BlockAccessListCodec.matchesHash(bal, header.getBlockAccessListHash()));
        assertEquals(bal, BlockAccessListCodec.decode(BlockAccessListCodec.encode(bal)));
        assertEquals(
                bal,
                web3j.ethGetBlockAccessList(
                                org.web3j.protocol.core.DefaultBlockParameter.valueOf(
                                        receipt.getBlockNumber()))
                        .send()
                        .getBlockAccessList()
                        .orElseThrow());
        for (var reference :
                List.of(
                        BlockReference.byNumber(receipt.getBlockNumber()),
                        BlockReference.byHash(receipt.getBlockHash()),
                        BlockReference.byHash(receipt.getBlockHash(), true),
                        BlockReference.byHash(receipt.getBlockHash(), false))) {
            var referenced = web3j.ethGetBlockAccessList(reference).send();
            assertFalse(
                    referenced.hasError(),
                    () -> referenced.hasError() ? referenced.getError().getMessage() : "");
            assertEquals(bal, referenced.getBlockAccessList().orElseThrow());
        }
        var pending = web3j.ethGetBlockAccessList(DefaultBlockParameterName.PENDING).send();
        assertFalse(pending.hasError());
        assertTrue(pending.getBlockAccessList().isEmpty());
        var unknown = web3j.ethGetBlockAccessList("0x" + "ff".repeat(32)).send();
        assertFalse(unknown.hasError());
        assertTrue(unknown.getBlockAccessList().isEmpty());
    }

    @Test
    void clientProducedRlpMatchesHeaderCommitment() throws Exception {
        Assumptions.assumeTrue(amsterdam, "BAL is not part of the pre-fork payload schema");
        var receipt = transfer.sendFunds(freshAddress(), BigDecimal.ONE, Convert.Unit.WEI).send();
        var payloadPath =
                java.nio.file.Path.of(
                        System.getProperty("glamsterdam.payloads"),
                        Numeric.encodeQuantity(receipt.getBlockNumber()) + ".json");
        for (int i = 0; i < 50 && !java.nio.file.Files.exists(payloadPath); i++) Thread.sleep(100);
        var payload =
                org.web3j.protocol.ObjectMapperFactory.getObjectMapper()
                        .readTree(java.nio.file.Files.readString(payloadPath))
                        .get("executionPayload");
        byte[] encoded = Numeric.hexStringToByteArray(payload.get("blockAccessList").asString());
        var decoded = BlockAccessListCodec.decode(encoded);
        assertFalse(decoded.accounts().isEmpty());
        assertArrayEquals(encoded, BlockAccessListCodec.encode(decoded));
        var header = web3j.ethGetBlockByHash(receipt.getBlockHash(), false).send().getBlock();
        assertTrue(BlockAccessListCodec.matchesHash(decoded, header.getBlockAccessListHash()));
        if (System.getProperty("glamsterdam.client").equals("besu")) {
            assertEquals(
                    decoded,
                    web3j.ethGetBlockAccessList(receipt.getBlockHash())
                            .send()
                            .getBlockAccessList()
                            .orElseThrow());
        }
    }

    @Test
    void existingComputeAndPrecompileCallsRemainUsable() throws Exception {
        String input = "0x" + "ab".repeat(128);
        String sha256 = "0x0000000000000000000000000000000000000002";
        var call =
                web3j.ethCall(
                                Transaction.createEthCallTransaction(sender, sha256, input),
                                DefaultBlockParameterName.LATEST)
                        .send();
        assertFalse(call.hasError());
        assertEquals(
                Numeric.toHexString(
                        java.security.MessageDigest.getInstance("SHA-256")
                                .digest(Numeric.hexStringToByteArray(input))),
                call.getValue());
        var estimate =
                web3j.ethEstimateGas(Transaction.createEthCallTransaction(sender, sha256, input))
                        .send();
        assertFalse(estimate.hasError());
        assertTrue(estimate.getAmountUsed().signum() > 0);
    }

    private TransactionReceipt mined(EthSendTransaction sent) throws Exception {
        assertFalse(sent.hasError(), () -> sent.hasError() ? sent.getError().getMessage() : "");
        return new PollingTransactionReceiptProcessor(web3j, 100, 100)
                .waitForTransactionReceipt(sent.getTransactionHash());
    }

    private void assertTransferLog(TransactionReceipt receipt, String recipient) {
        var logs =
                receipt.getLogs().stream()
                        .filter(l -> SYSTEM.equalsIgnoreCase(l.getAddress()))
                        .toList();
        if (!amsterdam) {
            assertTrue(logs.isEmpty());
            return;
        }
        assertEquals(1, logs.size());
        assertEquals(
                "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef",
                logs.get(0).getTopics().get(0));
        assertEquals(
                "0x" + "00".repeat(12) + recipient.substring(2), logs.get(0).getTopics().get(2));
        assertEquals(BigInteger.ONE, Numeric.toBigInt(logs.get(0).getData()));
    }

    private BigInteger balance(String address) throws Exception {
        return web3j.ethGetBalance(address, DefaultBlockParameterName.LATEST).send().getBalance();
    }

    private String freshAddress() {
        return "0x" + Hash.sha3String(UUID.randomUUID().toString()).substring(26);
    }
}
