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
package org.web3j.tx;

import java.math.BigInteger;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.gas.StaticGasProvider;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ContractEmitterTest {
    private static final String TOKEN = "0xabcdefabcdefabcdefabcdefabcdefabcdefabcd";
    private static final String OTHER = "0x1111111111111111111111111111111111111111";
    private static final String SYSTEM = "0xfffffffffffffffffffffffffffffffffffffffe";
    private static final Event TRANSFER =
            new Event(
                    "Transfer",
                    List.of(
                            new TypeReference<Address>(true) {},
                            new TypeReference<Address>(true) {},
                            new TypeReference<Uint256>() {}));

    @Test
    void instanceReceiptMethodsExcludeSystemAndOtherTokenLogs() {
        Contract contract = contract(TOKEN);
        Log own = log(TOKEN.toUpperCase(), 7);
        TransactionReceipt receipt = receipt(log(SYSTEM, 99), log(OTHER, 8), own, log(null, 9));
        var values = contract.extractEventParameters(TRANSFER, receipt);
        assertEquals(1, values.size());
        assertEquals(BigInteger.valueOf(7), values.get(0).getNonIndexedValues().get(0).getValue());
        var withLog = contract.extractEventParametersWithLog(TRANSFER, receipt);
        assertEquals(1, withLog.size());
        assertSame(own, withLog.get(0).getLog());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "."})
    void instanceReceiptMethodsRejectUnresolvedContractAddress(String address) {
        Contract contract = contract(address);
        for (TransactionReceipt receipt : List.of(receipt(), receipt(log(TOKEN, 7)))) {
            IllegalStateException valuesError =
                    assertThrows(
                            IllegalStateException.class,
                            () -> contract.extractEventParameters(TRANSFER, receipt));
            IllegalStateException logsError =
                    assertThrows(
                            IllegalStateException.class,
                            () -> contract.extractEventParametersWithLog(TRANSFER, receipt));
            assertEquals(
                    "Contract address must be set to extract receipt events",
                    valuesError.getMessage());
            assertEquals(valuesError.getMessage(), logsError.getMessage());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void receiptMethodsNormalizeAddressPrefixes(boolean prefixlessContract) {
        String contractAddress = prefixlessContract ? TOKEN.substring(2) : TOKEN;
        String logAddress = prefixlessContract ? TOKEN : TOKEN.substring(2);
        Contract contract = contract(contractAddress);
        Log own = log(logAddress.toUpperCase(), 7);
        TransactionReceipt receipt = receipt(log(SYSTEM, 99), log(OTHER, 8), own, log(null, 9));

        var values = contract.extractEventParameters(TRANSFER, receipt);
        assertEquals(1, values.size());
        assertEquals(BigInteger.valueOf(7), values.get(0).getNonIndexedValues().get(0).getValue());
        var withLog = contract.extractEventParametersWithLog(TRANSFER, receipt);
        assertEquals(1, withLog.size());
        assertSame(own, withLog.get(0).getLog());
        var scoped =
                Contract.staticExtractEventParametersWithLog(TRANSFER, receipt, contractAddress);
        assertEquals(1, scoped.size());
        assertSame(own, scoped.get(0).getLog());
    }

    @Test
    void staticAddressOverloadScopesButOriginalStaticDecoderRetainsAllEmitters() {
        TransactionReceipt receipt = receipt(log(SYSTEM, 99), log(TOKEN, 7), log(OTHER, 8));
        assertEquals(3, Contract.staticExtractEventParametersWithLog(TRANSFER, receipt).size());
        assertEquals(
                1, Contract.staticExtractEventParametersWithLog(TRANSFER, receipt, TOKEN).size());
        assertEquals(
                1, Contract.staticExtractEventParametersWithLog(TRANSFER, receipt, SYSTEM).size());
        assertThrows(
                NullPointerException.class,
                () -> Contract.staticExtractEventParametersWithLog(TRANSFER, receipt, null));
    }

    @Test
    void excludesForeignMalformedLogBeforeAttemptingToDecode() {
        Log foreign = log(OTHER, 0);
        foreign.setTopics(List.of(EventEncoder.encode(TRANSFER)));
        foreign.setData("0x");
        TransactionReceipt receipt = receipt(foreign, log(TOKEN, 7));
        assertEquals(1, contract(TOKEN).extractEventParametersWithLog(TRANSFER, receipt).size());
        assertEquals(
                1, Contract.staticExtractEventParametersWithLog(TRANSFER, receipt, TOKEN).size());
    }

    private static Contract contract(String address) {
        return new Contract(
                "",
                address,
                mock(Web3j.class),
                mock(TransactionManager.class),
                new StaticGasProvider(BigInteger.ONE, BigInteger.valueOf(21000))) {};
    }

    private static TransactionReceipt receipt(Log... logs) {
        TransactionReceipt receipt = new TransactionReceipt();
        receipt.setLogs(List.of(logs));
        return receipt;
    }

    private static Log log(String emitter, int value) {
        Log log = new Log();
        log.setAddress(emitter);
        log.setTopics(
                List.of(
                        EventEncoder.encode(TRANSFER),
                        "0x" + "00".repeat(32),
                        "0x" + "00".repeat(12) + OTHER.substring(2)));
        log.setData(Numeric.toHexStringWithPrefixZeroPadded(BigInteger.valueOf(value), 64));
        return log;
    }
}
