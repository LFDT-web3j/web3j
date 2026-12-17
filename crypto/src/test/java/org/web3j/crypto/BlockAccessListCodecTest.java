/*
 * Copyright 2026 Web3 Labs Ltd.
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
package org.web3j.crypto;

import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import com.sun.management.ThreadMXBean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.web3j.crypto.BlockAccessList.AccountChanges;
import org.web3j.crypto.BlockAccessList.BalanceChange;
import org.web3j.crypto.BlockAccessList.CodeChange;
import org.web3j.crypto.BlockAccessList.NonceChange;
import org.web3j.crypto.BlockAccessList.SlotChanges;
import org.web3j.crypto.BlockAccessList.StorageChange;
import org.web3j.rlp.RlpEncoder;
import org.web3j.rlp.RlpList;
import org.web3j.rlp.RlpString;
import org.web3j.rlp.RlpType;
import org.web3j.utils.Numeric;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.web3j.crypto.BlockAccessListTest.ADDRESS;
import static org.web3j.crypto.BlockAccessListTest.readOnly;

class BlockAccessListCodecTest {
    @ParameterizedTest
    @ValueSource(strings = {"encode", "hash", "matchesHash"})
    void largeAccessListsHaveBoundedAllocation(String method) {
        var bean = ManagementFactory.getThreadMXBean();
        assumeTrue(bean instanceof ThreadMXBean);
        ThreadMXBean allocations = (ThreadMXBean) bean;
        assumeTrue(
                allocations.isThreadAllocatedMemorySupported()
                        && allocations.isThreadAllocatedMemoryEnabled());
        var bal =
                new BlockAccessList(
                        IntStream.rangeClosed(1, 2048)
                                .mapToObj(
                                        index ->
                                                readOnly(
                                                        Numeric.toHexStringWithPrefixZeroPadded(
                                                                BigInteger.valueOf(index), 40)))
                                .toList());
        byte[] encoded = BlockAccessListCodec.encode(bal);
        String hash = BlockAccessListCodec.hash(bal);
        Runnable operation =
                switch (method) {
                    case "encode" -> () ->
                            assertArrayEquals(encoded, BlockAccessListCodec.encode(bal));
                    case "hash" -> () -> assertEquals(hash, BlockAccessListCodec.hash(bal));
                    case "matchesHash" -> () ->
                            assertTrue(BlockAccessListCodec.matchesHash(bal, hash));
                    default -> throw new IllegalArgumentException(method);
                };
        operation.run();

        long threadId = Thread.currentThread().threadId();
        long before = allocations.getThreadAllocatedBytes(threadId);
        operation.run();
        long allocated = allocations.getThreadAllocatedBytes(threadId) - before;

        // Allow per-account object overhead, but reject repeated copying of the growing list.
        assertTrue(
                allocated < encoded.length * 128L,
                method + " allocated " + allocated + " bytes for " + encoded.length);
    }

    @ParameterizedTest
    @ValueSource(strings = {"geth", "besu"})
    void matchesIndependentClientPayloadAndHeader(String client) throws Exception {
        byte[] encoded;
        String hash;
        try (var rlp = getClass().getResourceAsStream("/glamsterdam/" + client + ".rlp");
                var commitment =
                        getClass().getResourceAsStream("/glamsterdam/" + client + ".hash")) {
            assertNotNull(rlp);
            assertNotNull(commitment);
            encoded =
                    Numeric.hexStringToByteArray(
                            new String(rlp.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                                    .trim());
            hash =
                    new String(commitment.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                            .trim();
        }
        var decoded = BlockAccessListCodec.decode(encoded);
        assertFalse(decoded.accounts().isEmpty());
        assertArrayEquals(encoded, BlockAccessListCodec.encode(decoded));
        assertTrue(BlockAccessListCodec.matchesHash(decoded, hash));
    }

    @Test
    void emptyListHasTheSpecifiedCommitment() {
        var bal = new BlockAccessList(List.of());
        assertEquals("0xc0", Numeric.toHexString(BlockAccessListCodec.encode(bal)));
        assertEquals(
                "0x1dcc4de8dec75d7aab85b567b6ccd41ad312451b948a7413f0a142fd40d49347",
                BlockAccessListCodec.hash(bal));
        assertEquals(bal, BlockAccessListCodec.decode(new byte[] {(byte) 0xc0}));
    }

    @Test
    void encodesReadOnlyAccountWithSixFieldsAndFixedWidthAddress() {
        var bal = new BlockAccessList(List.of(readOnly(ADDRESS)));
        assertEquals(
                "0xdbda94" + ADDRESS.substring(2) + "c0c0c0c0c0",
                Numeric.toHexString(BlockAccessListCodec.encode(bal)));
        assertEquals(bal, BlockAccessListCodec.decode(BlockAccessListCodec.encode(bal)));
    }

    @Test
    void matchesManuallyEncodedExecutionSpecExample() {
        // Input from execution-specs 16898000911c1e3caa57be08509536c10ae92d3e,
        // test_bal_serialization_roundtrip_zero_padded_hex. Expected RLP is hand-derived;
        // test-vector JSON uses padded integers, whereas canonical RLP uses minimal integers.
        var bal =
                new BlockAccessList(
                        List.of(
                                new AccountChanges(
                                        ADDRESS,
                                        List.of(
                                                new SlotChanges(
                                                        BigInteger.valueOf(12),
                                                        List.of(
                                                                new StorageChange(
                                                                        1, BigInteger.valueOf(255)),
                                                                new StorageChange(
                                                                        2,
                                                                        BigInteger.valueOf(
                                                                                4096))))),
                                        List.of(
                                                ONE,
                                                BigInteger.valueOf(15),
                                                BigInteger.valueOf(256)),
                                        List.of(new BalanceChange(1, BigInteger.valueOf(15))),
                                        List.of(
                                                new NonceChange(1, BigInteger.valueOf(12)),
                                                new NonceChange(2, BigInteger.valueOf(255))),
                                        List.of(new CodeChange(3, "0xdead")))));
        String expected =
                "0xf83cf83a94"
                        + ADDRESS.substring(2)
                        + "cccb0cc9c30181ffc402821000"
                        + "c5010f820100"
                        + "c3c2010f"
                        + "c7c2010cc30281ff"
                        + "c5c40382dead";
        assertEquals(expected, Numeric.toHexString(BlockAccessListCodec.encode(bal)));
        assertEquals(bal, BlockAccessListCodec.decode(Numeric.hexStringToByteArray(expected)));
    }

    @Test
    void representsZeroAsAnEmptyIntegerAndRetainsEmptyCode() {
        var bal =
                new BlockAccessList(
                        List.of(
                                new AccountChanges(
                                        ADDRESS,
                                        List.of(
                                                new SlotChanges(
                                                        ZERO, List.of(new StorageChange(0, ZERO)))),
                                        List.of(ONE),
                                        List.of(new BalanceChange(0, ZERO)),
                                        List.of(new NonceChange(0, ZERO)),
                                        List.of(new CodeChange(0, "0x")))));
        String expected =
                "0xebea94" + ADDRESS.substring(2) + "c6c580c3c28080c101c3c28080c3c28080c3c28080";
        assertEquals(expected, Numeric.toHexString(BlockAccessListCodec.encode(bal)));
        assertEquals(bal, BlockAccessListCodec.decode(Numeric.hexStringToByteArray(expected)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 55, 56, 255, 256, 24576})
    void roundTripsLongCodeAndUnsignedMaxima(int codeSize) {
        BigInteger max256 = ONE.shiftLeft(256).subtract(ONE);
        BigInteger max64 = ONE.shiftLeft(64).subtract(ONE);
        var bal =
                new BlockAccessList(
                        List.of(
                                new AccountChanges(
                                        "0xffffffffffffffffffffffffffffffffffffffff",
                                        List.of(
                                                new SlotChanges(
                                                        max256,
                                                        List.of(
                                                                new StorageChange(
                                                                        0xffff_ffffL, max256)))),
                                        List.of(ZERO),
                                        List.of(new BalanceChange(0xffff_ffffL, max256)),
                                        List.of(new NonceChange(0xffff_ffffL, max64)),
                                        List.of(
                                                new CodeChange(
                                                        0xffff_ffffL,
                                                        "0x" + "ff".repeat(codeSize))))));
        assertEquals(bal, BlockAccessListCodec.decode(BlockAccessListCodec.encode(bal)));
    }

    @Test
    void verifiesHeaderCommitmentsAndDetectsChanges() {
        var empty = new BlockAccessList(List.of());
        var bal = new BlockAccessList(List.of(readOnly(ADDRESS)));
        String hash = BlockAccessListCodec.hash(bal);
        assertTrue(BlockAccessListCodec.matchesHash(bal, hash));
        assertFalse(BlockAccessListCodec.matchesHash(empty, hash));
        assertThrows(
                IllegalArgumentException.class,
                () -> BlockAccessListCodec.matchesHash(bal, "0x1234"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "80",
                "c0c0",
                "c180",
                "c1c1",
                "f800",
                "f80180",
                "f90038",
                "fbffffffff",
                "b83800",
                "c28101",
                "c6c5c4c3c2c1c0"
            })
    void rejectsMalformedRlp(String hex) {
        assertThrows(
                IllegalArgumentException.class,
                () -> BlockAccessListCodec.decode(Numeric.hexStringToByteArray(hex)));
    }

    @Test
    void rejectsEveryTruncationOfAValidEncoding() {
        byte[] encoded =
                BlockAccessListCodec.encode(new BlockAccessList(List.of(readOnly(ADDRESS))));
        for (int end = 0; end < encoded.length; end++) {
            byte[] truncated = Arrays.copyOf(encoded, end);
            assertThrows(
                    IllegalArgumentException.class, () -> BlockAccessListCodec.decode(truncated));
        }
    }

    @Test
    void rejectsPaddedZeroOversizedIntegersAndNoncanonicalOrdering() {
        for (byte[] invalid : List.of(new byte[] {0}, new byte[] {0, 1}, new byte[33])) {
            rejectAccount(new RlpList(RlpString.create(invalid)), new RlpList());
        }
        rejectAccount(new RlpList(RlpString.create(ONE), RlpString.create(ZERO)), new RlpList());
        rejectAccount(new RlpList(RlpString.create(ONE), RlpString.create(ONE)), new RlpList());
        rejectAccount(
                new RlpList(),
                new RlpList(
                        new RlpList(RlpString.create(ONE.shiftLeft(32)), RlpString.create(ZERO))));
        byte[] valid = BlockAccessListCodec.encode(new BlockAccessList(List.of(readOnly(ADDRESS))));
        RlpType account =
                ((RlpList) org.web3j.rlp.RlpDecoder.decode(valid).getValues().get(0))
                        .getValues()
                        .get(0);
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        BlockAccessListCodec.decode(
                                RlpEncoder.encode(new RlpList(account, account))));
    }

    private static void rejectAccount(RlpList reads, RlpList balances) {
        var account =
                new RlpList(
                        RlpString.create(Numeric.hexStringToByteArray(ADDRESS)),
                        new RlpList(),
                        reads,
                        balances,
                        new RlpList(),
                        new RlpList());
        assertThrows(
                IllegalArgumentException.class,
                () -> BlockAccessListCodec.decode(RlpEncoder.encode(new RlpList(account))));
    }
}
