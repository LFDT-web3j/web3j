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
package org.web3j.protocol.core.methods.response;

import java.math.BigInteger;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.node.ObjectNode;

import org.web3j.crypto.BlockAccessList;
import org.web3j.crypto.BlockAccessListCodec;
import org.web3j.protocol.ObjectMapperFactory;
import org.web3j.protocol.ResponseTester;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;

class EthGetBlockAccessListTest extends ResponseTester {
    private static final ObjectMapper MAPPER = ObjectMapperFactory.getObjectMapper();
    private static final String ADDRESS = "0xa94f5374fce5edbc8e2a8697c15331677e6ebf0b";
    private static final String ZERO_HASH = "0x" + "00".repeat(32);
    // execution-apis e4ba6c4fd2a6e5d770b262ca0fbfabfaee3b4e1f/src/eth/block.yaml
    private static final String ACCOUNT =
            """
            {
              "address":"%s",
              "storageChanges":[{"key":"%s","changes":[
                {"index":"0x0","value":"%s"},
                {"index":"0x1","value":"0x%s0100"}]}],
              "storageReads":[],
              "balanceChanges":[
                {"index":"0x0","value":"0x56bc75e2d63100000"},
                {"index":"0x1","value":"0x56bc75e2d63000000"}],
              "nonceChanges":[{"index":"0x0","value":"0x0"},{"index":"0x1","value":"0x1"}],
              "codeChanges":[]
            }
            """
                    .formatted(ADDRESS, ZERO_HASH, ZERO_HASH, "00".repeat(30));

    @Test
    void parsesUpstreamExampleThroughHttpServiceAndProducesCanonicalRlp() {
        buildResponse(response("[" + ACCOUNT + "]"));
        var result = deserialiseResponse(EthGetBlockAccessList.class);
        assertFalse(result.hasError());
        var bal = result.getBlockAccessList().orElseThrow();
        var account = bal.accounts().get(0);
        assertEquals(ADDRESS, account.address());
        assertEquals(BigInteger.ZERO, account.storageChanges().get(0).key());
        assertEquals(
                BigInteger.valueOf(256), account.storageChanges().get(0).changes().get(1).value());
        assertEquals(
                new BigInteger("56bc75e2d63100000", 16), account.balanceChanges().get(0).value());
        assertEquals(BigInteger.ONE, account.nonceChanges().get(1).value());
        assertEquals(
                "0xf845f84394"
                        + ADDRESS.substring(2)
                        + "cbca80c8c28080c401820100c0"
                        + "d8cb8089056bc75e2d63100000cb0189056bc75e2d63000000"
                        + "c6c28080c20101c0",
                Numeric.toHexString(BlockAccessListCodec.encode(bal)));
        assertEquals(bal, BlockAccessListCodec.decode(BlockAccessListCodec.encode(bal)));
        assertEquals(List.of(), account.codeChanges());
    }

    @Test
    void preservesFullUnsignedWidthsAndCodeBytes() {
        String account =
                """
                {
                  "address":"%s",
                  "storageChanges":[{"key":"0x%s","changes":[
                    {"index":"0xffffffff","value":"0x%s"}]}],
                  "storageReads":["%s"],
                  "balanceChanges":[{"index":"0xffffffff","value":"0x%s"}],
                  "nonceChanges":[{"index":"0xffffffff","value":"0xffffffffffffffff"}],
                  "codeChanges":[{"index":"0x0","code":"0x"},{"index":"0xffffffff","code":"0x00ff"}]
                }
                """
                        .formatted(
                                ADDRESS,
                                "ff".repeat(32),
                                "ff".repeat(32),
                                ZERO_HASH,
                                "ff".repeat(32));
        var bal = parse("[" + account + "]").getResult();
        var entry = bal.accounts().get(0);
        assertEquals(0xffff_ffffL, entry.nonceChanges().get(0).index());
        assertEquals(
                BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE),
                entry.nonceChanges().get(0).value());
        assertEquals(
                BigInteger.ONE.shiftLeft(256).subtract(BigInteger.ONE),
                entry.balanceChanges().get(0).value());
        assertEquals("0x00ff", entry.codeChanges().get(1).code());
        assertEquals(bal, BlockAccessListCodec.decode(BlockAccessListCodec.encode(bal)));
    }

    @Test
    void distinguishesNullFromAnEmptyList() {
        assertTrue(parse("null").getBlockAccessList().isEmpty());
        var empty = parse("[]");
        assertTrue(empty.getBlockAccessList().isPresent());
        assertEquals(new BlockAccessList(List.of()), empty.getResult());
        assertFalse(empty.hasError());
    }

    @Test
    void verifiesTheExistingBlockHeaderField() {
        buildResponse(
                """
                {"jsonrpc":"2.0","id":1,"result":{
                  "blockAccessListHash":"0x1dcc4de8dec75d7aab85b567b6ccd41ad312451b948a7413f0a142fd40d49347"
                }}
                """);
        EthBlock.Block block = deserialiseResponse(EthBlock.class).getBlock();
        assertTrue(
                BlockAccessListCodec.matchesHash(
                        parse("[]").getResult(), block.getBlockAccessListHash()));
        assertFalse(
                BlockAccessListCodec.matchesHash(
                        parse("[" + ACCOUNT + "]").getResult(), block.getBlockAccessListHash()));
    }

    @Test
    void preservesRpcErrorCodesMessagesAndData() {
        for (int code : new int[] {-32001, 4444, -32601, -32000}) {
            String message =
                    code == 4444
                            ? "Pruned history unavailable"
                            : code == -32001
                                    ? "Resource not found"
                                    : code == -32000 ? "Invalid input" : "Method not found";
            buildResponse(
                    """
                    {"jsonrpc":"2.0","id":1,"error":{"code":%d,"message":"%s","data":{"reason":"test"}}}
                    """
                            .formatted(code, message));
            var result = deserialiseResponse(EthGetBlockAccessList.class);
            assertTrue(result.hasError());
            assertEquals(code, result.getError().getCode());
            assertEquals(message, result.getError().getMessage());
            assertEquals("{\"reason\":\"test\"}", result.getError().getData());
            assertTrue(result.getBlockAccessList().isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "\"0xc0\"", "[null]", "[{}]", "42"})
    void rejectsWrongResultShapes(String result) {
        assertThrows(JacksonException.class, () -> parse(result));
    }

    @Test
    void malformedResultThrowsUncheckedMappingErrorThroughHttpService() {
        buildResponse(response("[{}]"));
        MismatchedInputException error =
                assertThrows(
                        MismatchedInputException.class,
                        () -> deserialiseResponse(EthGetBlockAccessList.class));
        assertTrue(error.getMessage().contains("Missing required field: address"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "storageChanges",
                "storageReads",
                "balanceChanges",
                "nonceChanges",
                "codeChanges"
            })
    void missingOrNullAccountListsAreEmpty(String field) {
        var node = (ObjectNode) MAPPER.readTree(ACCOUNT);
        node.set(field, MAPPER.createArrayNode());
        var expected = parse("[" + node + "]").getResult();
        node.remove(field);
        assertEquals(expected, parse("[" + node + "]").getResult());
        node.putNull(field);
        var actual = parse("[" + node + "]").getResult();
        assertEquals(expected, actual);
        assertTrue(BlockAccessListCodec.matchesHash(actual, BlockAccessListCodec.hash(expected)));
    }

    @Test
    void acceptsReadOnlyAccountWithAllListsOmittedOrNull() {
        var minimal = parse("[{\"address\":\"" + ADDRESS + "\"}]").getResult();
        var node = (ObjectNode) MAPPER.readTree(ACCOUNT);
        for (String field :
                List.of(
                        "storageChanges",
                        "storageReads",
                        "balanceChanges",
                        "nonceChanges",
                        "codeChanges")) {
            node.putNull(field);
        }
        assertEquals(minimal, parse("[" + node + "]").getResult());
        assertEquals(
                new BlockAccessList(
                        List.of(
                                new BlockAccessList.AccountChanges(
                                        ADDRESS, List.of(), List.of(), List.of(), List.of(),
                                        List.of()))),
                minimal);
        assertFalse(
                BlockAccessListCodec.matchesHash(
                        minimal,
                        BlockAccessListCodec.hash(parse("[" + ACCOUNT + "]").getResult())));
    }

    @Test
    void requiresAddressAndNonemptyWrittenSlotChanges() {
        var node = (ObjectNode) MAPPER.readTree(ACCOUNT);
        node.remove("address");
        assertThrows(JacksonException.class, () -> parse("[" + node + "]"));
        node.putNull("address");
        assertThrows(JacksonException.class, () -> parse("[" + node + "]"));
        var account = (ObjectNode) MAPPER.readTree(ACCOUNT);
        var slot = (ObjectNode) account.get("storageChanges").get(0);
        slot.remove("changes");
        assertThrows(JacksonException.class, () -> parse("[" + account + "]"));
        slot.putNull("changes");
        assertThrows(JacksonException.class, () -> parse("[" + account + "]"));
        slot.set("changes", MAPPER.createArrayNode());
        assertThrows(JacksonException.class, () -> parse("[" + account + "]"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "0x0",
                "0x1",
                "0x01",
                "0xabc",
                "0xffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"
            })
    void acceptsQuantityAndPaddedStorageIntegersWithIdenticalCommitments(String value) {
        String padded =
                Numeric.toHexStringWithPrefixZeroPadded(new BigInteger(value.substring(2), 16), 64);
        var compact = parse("[" + ACCOUNT.replace(ZERO_HASH, value) + "]").getResult();
        var canonical = parse("[" + ACCOUNT.replace(ZERO_HASH, padded) + "]").getResult();
        assertEquals(canonical, compact);
        assertArrayEquals(
                BlockAccessListCodec.encode(canonical), BlockAccessListCodec.encode(compact));
        assertTrue(BlockAccessListCodec.matchesHash(compact, BlockAccessListCodec.hash(canonical)));
        var reads =
                parse("[{\"address\":\"" + ADDRESS + "\",\"storageReads\":[\"" + value + "\"]}]")
                        .getResult();
        assertEquals(
                List.of(new BigInteger(value.substring(2), 16)),
                reads.accounts().get(0).storageReads());
    }

    @Test
    void rejectsInvalidWireWidthsQuantitiesAndOrder() {
        for (String invalid :
                List.of(
                        ACCOUNT.replace(ZERO_HASH, "0x"),
                        ACCOUNT.replace(ZERO_HASH, "0x" + "1".repeat(65)),
                        ACCOUNT.replace(ZERO_HASH, "0x-1"),
                        ACCOUNT.replace(ZERO_HASH, "0xgg"),
                        ACCOUNT.replace("\"index\":\"0x0\"", "\"index\":\"0x00\""),
                        ACCOUNT.replace("\"index\":\"0x0\"", "\"index\":\"0x100000000\""),
                        ACCOUNT.replace("\"index\":\"0x0\"", "\"index\":0"),
                        ACCOUNT.replace("\"index\":\"0x1\"", "\"index\":\"0x0\""),
                        ACCOUNT.replace(ADDRESS, "0x1234"),
                        ACCOUNT.replace("\"value\":\"0x1\"", "\"value\":\"0x10000000000000000\""),
                        ACCOUNT.replace("\"storageReads\":[]", "\"storageReads\":{}"))) {
            assertThrows(JacksonException.class, () -> parse("[" + invalid + "]"), invalid);
        }
        assertThrows(JacksonException.class, () -> parse("[" + ACCOUNT + "," + ACCOUNT + "]"));
    }

    private static String response(String result) {
        return "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":" + result + "}";
    }

    private static EthGetBlockAccessList parse(String result) {
        return MAPPER.readValue(response(result), EthGetBlockAccessList.class);
    }
}
