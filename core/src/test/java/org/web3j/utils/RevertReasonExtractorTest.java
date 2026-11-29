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
package org.web3j.utils;

import java.io.IOException;
import java.math.BigInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
public class RevertReasonExtractorTest {

    private Web3j web3j;
    private Request<?, EthCall> ethCallRequest;
    private EthCall ethCall;
    private TransactionReceipt receipt;

    @BeforeEach
    public void setUp() {
        web3j = mock(Web3j.class);
        ethCallRequest = mock(Request.class);
        ethCall = mock(EthCall.class);
        receipt = new TransactionReceipt();
        receipt.setFrom("0x1111111111111111111111111111111111111111");
        receipt.setTo("0x2222222222222222222222222222222222222222");
        receipt.setBlockNumber("0xa");
    }

    @Test
    public void extractRevertReasonReturnsExistingReasonFromReceipt() throws IOException {
        receipt.setRevertReason("Execution reverted: out of stock");

        String reason =
                RevertReasonExtractor.extractRevertReason(
                        receipt, "0xabcdef", web3j, true, BigInteger.ZERO);

        assertEquals("Execution reverted: out of stock", reason);
        verify(web3j, never()).ethCall(any(Transaction.class), any(DefaultBlockParameter.class));
    }

    @Test
    public void extractRevertReasonCallsEthCallWhenEnabledAndCachesOnReceipt() throws IOException {
        when(ethCall.getRevertReason()).thenReturn("ERC20: transfer amount exceeds balance");
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String reason =
                RevertReasonExtractor.extractRevertReason(
                        receipt, "0xa9059cbb", web3j, true, BigInteger.TEN);

        assertEquals("ERC20: transfer amount exceeds balance", reason);
        assertEquals("ERC20: transfer amount exceeds balance", receipt.getRevertReason());

        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        ArgumentCaptor<DefaultBlockParameter> blockCaptor =
                ArgumentCaptor.forClass(DefaultBlockParameter.class);
        verify(web3j).ethCall(txCaptor.capture(), blockCaptor.capture());

        assertEquals(receipt.getFrom(), txCaptor.getValue().getFrom());
        assertEquals(receipt.getTo(), txCaptor.getValue().getTo());
        assertEquals("0xa9059cbb", txCaptor.getValue().getData());
        assertEquals(Numeric.encodeQuantity(BigInteger.TEN), txCaptor.getValue().getValue());
    }

    @Test
    public void extractRevertReasonReturnsMissingReasonWhenCallDisabled() throws IOException {
        String reason =
                RevertReasonExtractor.extractRevertReason(
                        receipt, "0xabcdef", web3j, false, BigInteger.ZERO);

        assertEquals(RevertReasonExtractor.MISSING_REASON, reason);
        verify(web3j, never()).ethCall(any(Transaction.class), any(DefaultBlockParameter.class));
    }

    @Test
    public void extractRevertReasonReturnsMissingReasonWhenEthCallReturnsNull() throws IOException {
        when(ethCall.getRevertReason()).thenReturn(null);
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String reason =
                RevertReasonExtractor.extractRevertReason(
                        receipt, "0xabcdef", web3j, true, BigInteger.ZERO);

        assertEquals(RevertReasonExtractor.MISSING_REASON, reason);
        assertNull(receipt.getRevertReason());
    }

    @Test
    public void retrieveRevertReasonReturnsNullWhenBlockNumberIsNull() throws IOException {
        TransactionReceipt mockReceipt = mock(TransactionReceipt.class);
        when(mockReceipt.getBlockNumber()).thenReturn(null);

        String reason =
                RevertReasonExtractor.retrieveRevertReason(
                        mockReceipt, "0xabcdef", web3j, BigInteger.ZERO);

        assertNull(reason);
        verify(web3j, never()).ethCall(any(Transaction.class), any(DefaultBlockParameter.class));
    }

    @Test
    public void extractRevertReasonEncodedDataSuccess() throws IOException {
        when(ethCall.getRevertReasonEncodedData())
                .thenReturn("0x08c379a000000000000000000000000000000000");
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String encodedData =
                RevertReasonExtractor.extractRevertReasonEncodedData(
                        receipt, "0xabcdef", web3j, BigInteger.ONE);

        assertEquals("0x08c379a000000000000000000000000000000000", encodedData);
    }

    @Test
    public void extractRevertReasonEncodedDataReturnsMissingReasonWhenNull() throws IOException {
        when(ethCall.getRevertReasonEncodedData()).thenReturn(null);
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String encodedData =
                RevertReasonExtractor.extractRevertReasonEncodedData(
                        receipt, "0xabcdef", web3j, BigInteger.ZERO);

        assertEquals(RevertReasonExtractor.MISSING_REASON, encodedData);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void extractRevertReasonDeprecatedOverloadDelegatesWithNullWei() throws IOException {
        when(ethCall.getRevertReason()).thenReturn("Execution reverted");
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String reason = RevertReasonExtractor.extractRevertReason(receipt, "0xabcdef", web3j, true);

        assertEquals("Execution reverted", reason);

        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(web3j).ethCall(txCaptor.capture(), any(DefaultBlockParameter.class));
        assertNull(txCaptor.getValue().getValue());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void retrieveRevertReasonDeprecatedOverloadDelegatesWithNullWei() throws IOException {
        when(ethCall.getRevertReason()).thenReturn("Custom revert");
        when(ethCallRequest.send()).thenReturn(ethCall);
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        String reason = RevertReasonExtractor.retrieveRevertReason(receipt, "0xabcdef", web3j);

        assertEquals("Custom revert", reason);

        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(web3j).ethCall(txCaptor.capture(), any(DefaultBlockParameter.class));
        assertNull(txCaptor.getValue().getValue());
    }

    @Test
    public void retrieveRevertReasonPropagatesIOException() throws IOException {
        when(ethCallRequest.send()).thenThrow(new IOException("Connection reset"));
        when(web3j.ethCall(any(Transaction.class), any(DefaultBlockParameter.class)))
                .thenReturn((Request) ethCallRequest);

        assertThrows(
                IOException.class,
                () ->
                        RevertReasonExtractor.retrieveRevertReason(
                                receipt, "0xabcdef", web3j, BigInteger.ZERO));
    }
}
