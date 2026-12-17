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

import java.math.BigDecimal;
import java.math.BigInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.SampleKeys;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthEstimateGas;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.utils.Convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransferTest extends ManagedTransactionTester {

    protected TransactionReceipt transactionReceipt;

    @BeforeEach
    @Override
    public void setUp() throws Exception {
        super.setUp();
        transactionReceipt = prepareTransfer();
        EthEstimateGas estimate = new EthEstimateGas();
        estimate.setResult("0x5208");
        Request request = org.mockito.Mockito.mock(Request.class);
        org.mockito.Mockito.when(request.send()).thenReturn(estimate);
        org.mockito.Mockito.when(web3j.ethEstimateGas(org.mockito.ArgumentMatchers.any()))
                .thenReturn(request);
    }

    @Test
    void testSendFunds() throws Exception {
        assertEquals(
                sendFunds(SampleKeys.CREDENTIALS, ADDRESS, BigDecimal.TEN, Convert.Unit.ETHER),
                (transactionReceipt));
    }

    @Test
    void testTransferInvalidValue() {

        assertThrows(
                UnsupportedOperationException.class,
                () ->
                        sendFunds(
                                SampleKeys.CREDENTIALS,
                                ADDRESS,
                                new BigDecimal(0.1),
                                Convert.Unit.WEI));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", ".", " . "})
    @SuppressWarnings("unchecked")
    void rejectsMissingEip1559RecipientsBeforeSubmission(String recipient) throws Exception {
        EthChainId chainId = new EthChainId();
        chainId.setResult("0x1");
        Request chainIdRequest = mock(Request.class);
        when(chainIdRequest.send()).thenReturn(chainId);
        when(web3j.ethChainId()).thenReturn(chainIdRequest);

        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Transfer.sendFundsEIP1559(
                                        web3j,
                                        SampleKeys.CREDENTIALS,
                                        recipient,
                                        BigDecimal.ONE,
                                        Convert.Unit.WEI,
                                        BigInteger.valueOf(100000),
                                        BigInteger.ONE,
                                        BigInteger.TEN)
                                .send());

        verify(web3j, never()).ethGetTransactionCount(anyString(), any());
        verify(web3j, never()).ethSendRawTransaction(anyString());
    }

    protected TransactionReceipt sendFunds(
            Credentials credentials, String toAddress, BigDecimal value, Convert.Unit unit)
            throws Exception {
        return new Transfer(web3j, getVerifiedTransactionManager(credentials))
                .sendFunds(toAddress, value, unit)
                .send();
    }
}
