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

import org.junit.jupiter.api.Test;

import org.web3j.protocol.ResponseTester;

import static org.junit.jupiter.api.Assertions.*;

class HeaderResponseTest extends ResponseTester {
    @Test
    void headerOnlyResponsePreservesForkFieldsAndUnsignedSlot() {
        buildResponse(
                """
                {"jsonrpc":"2.0","id":1,"result":{
                  "number":"0x8000000000000000","gasLimit":"0x100000000","gasUsed":"0x80000000",
                  "slotNumber":"0xffffffffffffffff","blockAccessListHash":"0x%s",
                  "requestsHash":"0x%s","parentBeaconBlockRoot":"0x%s","withdrawalsRoot":"0x%s",
                  "blobGasUsed":"0x0","excessBlobGas":"0x0","baseFeePerGas":"0x7"
                }}
                """
                        .formatted(
                                "ab".repeat(32),
                                "cd".repeat(32),
                                "ef".repeat(32),
                                "12".repeat(32)));
        var response = deserialiseResponse(EthBlock.class);
        assertFalse(response.hasError());
        var header = response.getBlock();
        assertEquals(BigInteger.ONE.shiftLeft(63), header.getNumber());
        assertEquals(BigInteger.ONE.shiftLeft(32), header.getGasLimit());
        assertEquals(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE), header.getSlotNumber());
        assertEquals("0x" + "ab".repeat(32), header.getBlockAccessListHash());
        assertEquals("0x" + "cd".repeat(32), header.getRequestsHash());
        assertEquals("0x" + "ef".repeat(32), header.getParentBeaconBlockRoot());
        assertEquals("0x" + "12".repeat(32), header.getWithdrawalsRoot());
        assertNull(header.getTransactions());
        assertNull(header.getWithdrawals());
        assertNull(header.getUncles());
    }

    @Test
    void omittedAndExplicitlyNullForkFieldsRemainAbsent() {
        for (String fields :
                new String[] {"", ",\"slotNumber\":null,\"blockAccessListHash\":null"}) {
            buildResponse(
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"number\":\"0x1\"" + fields + "}}");
            var header = deserialiseResponse(EthBlock.class).getBlock();
            assertNull(header.getSlotNumber());
            assertNull(header.getBlockAccessListHash());
        }
    }

    @Test
    void unknownOrPendingHeaderIsNullWithoutAnError() {
        buildResponse("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":null}");
        var response = deserialiseResponse(EthBlock.class);
        assertFalse(response.hasError());
        assertNull(response.getBlock());
    }

    @Test
    void pruningErrorIsNotMistakenForUnknownHeader() {
        buildResponse(
                """
                {"jsonrpc":"2.0","id":1,"error":{
                  "code":4444,"message":"Pruned history unavailable","data":"header pruned"}}
                """);
        var response = deserialiseResponse(EthBlock.class);
        assertTrue(response.hasError());
        assertEquals(4444, response.getError().getCode());
        assertEquals("Pruned history unavailable", response.getError().getMessage());
        assertEquals("\"header pruned\"", response.getError().getData());
        assertNull(response.getBlock());
    }
}
