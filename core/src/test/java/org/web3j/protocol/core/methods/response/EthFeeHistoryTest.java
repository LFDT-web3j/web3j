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
import tools.jackson.databind.ObjectMapper;

import org.web3j.protocol.ObjectMapperFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

public class EthFeeHistoryTest {

    private final ObjectMapper objectMapper = ObjectMapperFactory.getObjectMapper();

    @Test
    public void testDeserializeEthFeeHistory() throws Exception {
        String json =
                """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "result": {
                        "oldestBlock": "0xa",
                        "baseFeePerGas": ["0x7", "0x8"],
                        "gasUsedRatio": [0.5, 0.6],
                        "reward": [
                            ["0x1", "0x2"],
                            ["0x3", "0x4"]
                        ]
                    }
                }
                """;

        EthFeeHistory response = objectMapper.readValue(json, EthFeeHistory.class);

        assertNotNull(response);
        EthFeeHistory.FeeHistory feeHistory = response.getFeeHistory();
        assertNotNull(feeHistory);

        assertEquals(BigInteger.valueOf(10), feeHistory.getOldestBlock());
        assertEquals("0xa", feeHistory.getOldestBlockRaw());

        assertEquals(
                List.of(BigInteger.valueOf(7), BigInteger.valueOf(8)),
                feeHistory.getBaseFeePerGas());
        assertEquals(List.of("0x7", "0x8"), feeHistory.getBaseFeePerGasRaw());

        assertEquals(List.of(0.5, 0.6), feeHistory.getGasUsedRatio());

        List<List<BigInteger>> expectedRewards =
                List.of(
                        List.of(BigInteger.valueOf(1), BigInteger.valueOf(2)),
                        List.of(BigInteger.valueOf(3), BigInteger.valueOf(4)));
        assertEquals(expectedRewards, feeHistory.getReward());

        List<List<String>> expectedRewardsRaw =
                List.of(List.of("0x1", "0x2"), List.of("0x3", "0x4"));
        assertEquals(expectedRewardsRaw, feeHistory.getRewardRaw());
    }

    @Test
    public void testDeserializeNullResult() throws Exception {
        String json =
                """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "result": null
                }
                """;

        EthFeeHistory response = objectMapper.readValue(json, EthFeeHistory.class);
        assertNotNull(response);
        assertNull(response.getFeeHistory());
    }

    @Test
    public void testFeeHistorySettersAndGetters() {
        EthFeeHistory.FeeHistory feeHistory = new EthFeeHistory.FeeHistory();

        feeHistory.setOldestBlock("0x10");
        assertEquals("0x10", feeHistory.getOldestBlockRaw());
        assertEquals(BigInteger.valueOf(16), feeHistory.getOldestBlock());

        feeHistory.setBaseFeePerGas(List.of("0x5", "0x6"));
        assertEquals(List.of("0x5", "0x6"), feeHistory.getBaseFeePerGasRaw());
        assertEquals(
                List.of(BigInteger.valueOf(5), BigInteger.valueOf(6)),
                feeHistory.getBaseFeePerGas());

        feeHistory.setGasUsedRatio(List.of(0.25, 0.75));
        assertEquals(List.of(0.25, 0.75), feeHistory.getGasUsedRatio());

        feeHistory.setReward(List.of(List.of("0x100")));
        assertEquals(List.of(List.of("0x100")), feeHistory.getRewardRaw());
        assertEquals(List.of(List.of(BigInteger.valueOf(256))), feeHistory.getReward());
    }

    @Test
    public void testFeeHistoryEqualsAndHashCode() {
        EthFeeHistory.FeeHistory feeHistory1 =
                new EthFeeHistory.FeeHistory(
                        "0x1", List.of(List.of("0x2")), List.of("0x3"), List.of(0.5));

        EthFeeHistory.FeeHistory feeHistory2 =
                new EthFeeHistory.FeeHistory(
                        "0x1", List.of(List.of("0x2")), List.of("0x3"), List.of(0.5));

        EthFeeHistory.FeeHistory differentBlock =
                new EthFeeHistory.FeeHistory(
                        "0x99", List.of(List.of("0x2")), List.of("0x3"), List.of(0.5));

        EthFeeHistory.FeeHistory differentReward =
                new EthFeeHistory.FeeHistory(
                        "0x1", List.of(List.of("0x99")), List.of("0x3"), List.of(0.5));

        EthFeeHistory.FeeHistory differentBaseFee =
                new EthFeeHistory.FeeHistory(
                        "0x1", List.of(List.of("0x2")), List.of("0x99"), List.of(0.5));

        EthFeeHistory.FeeHistory differentGasUsed =
                new EthFeeHistory.FeeHistory(
                        "0x1", List.of(List.of("0x2")), List.of("0x3"), List.of(0.99));

        assertEquals(feeHistory1, feeHistory1);
        assertEquals(feeHistory1, feeHistory2);
        assertEquals(feeHistory1.hashCode(), feeHistory2.hashCode());

        assertNotEquals(feeHistory1, null);
        assertNotEquals(feeHistory1, "someString");
        assertNotEquals(feeHistory1, differentBlock);
        assertNotEquals(feeHistory1, differentReward);
        assertNotEquals(feeHistory1, differentBaseFee);
        assertNotEquals(feeHistory1, differentGasUsed);

        EthFeeHistory.FeeHistory empty1 = new EthFeeHistory.FeeHistory();
        EthFeeHistory.FeeHistory empty2 = new EthFeeHistory.FeeHistory();
        assertEquals(empty1, empty2);
        assertEquals(empty1.hashCode(), empty2.hashCode());
        assertNotEquals(empty1, feeHistory1);
    }
}
