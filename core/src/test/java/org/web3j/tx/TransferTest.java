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

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import org.web3j.crypto.Credentials;
import org.web3j.crypto.Hash;
import org.web3j.crypto.SampleKeys;
import org.web3j.crypto.TransactionDecoder;
import org.web3j.crypto.transaction.type.Transaction1559;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.Response;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthEstimateGas;
import org.web3j.protocol.core.methods.response.EthGetTransactionReceipt;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.exceptions.JsonRpcError;
import org.web3j.utils.Convert;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransferTest extends ManagedTransactionTester {

    protected TransactionReceipt transactionReceipt;
    private Request<?, EthEstimateGas> estimateRequest;

    @BeforeEach
    @Override
    @SuppressWarnings("unchecked")
    public void setUp() throws Exception {
        super.setUp();
        transactionReceipt = prepareTransfer();
        EthEstimateGas estimate = new EthEstimateGas();
        estimate.setResult("0x5208");
        estimateRequest = mock(Request.class);
        when(estimateRequest.send()).thenReturn(estimate);
        when(web3j.ethEstimateGas(any())).thenReturn((Request) estimateRequest);

        EthChainId chainId = new EthChainId();
        chainId.setResult("0xaa36a7");
        Request chainIdRequest = mock(Request.class);
        when(chainIdRequest.send()).thenReturn(chainId);
        when(web3j.ethChainId()).thenReturn(chainIdRequest);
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
    void rejectsMissingEip1559RecipientsBeforeSubmission(String recipient) throws Exception {
        for (BigInteger gasLimit : new BigInteger[] {null, BigInteger.valueOf(100000)}) {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            Transfer.sendFundsEIP1559(
                                            web3j,
                                            SampleKeys.CREDENTIALS,
                                            recipient,
                                            BigDecimal.ONE,
                                            Convert.Unit.WEI,
                                            gasLimit,
                                            BigInteger.ONE,
                                            BigInteger.TEN)
                                    .send());
        }

        verify(web3j, never()).ethEstimateGas(any());
        verify(web3j, never()).ethGetTransactionCount(anyString(), any());
        verify(web3j, never()).ethSendRawTransaction(anyString());
    }

    @ParameterizedTest
    @ValueSource(longs = {204600, 4294967295L})
    void estimatesEip1559GasWithCompleteTransactionAndSignsTheEstimatedLimit(long gas)
            throws Exception {
        prepareEip1559Submission();
        EthEstimateGas estimate = new EthEstimateGas();
        estimate.setResult(Numeric.encodeQuantity(BigInteger.valueOf(gas)));
        when(estimateRequest.send()).thenReturn(estimate);

        assertSame(transactionReceipt, sendFundsEip1559(null));

        ArgumentCaptor<Transaction> capture = ArgumentCaptor.forClass(Transaction.class);
        verify(web3j).ethEstimateGas(capture.capture());
        Transaction tx = capture.getValue();
        assertEquals(SampleKeys.ADDRESS, tx.getFrom());
        assertEquals(ADDRESS, tx.getTo());
        assertEquals("0xa", tx.getValue());
        assertEquals("0x", tx.getData());
        assertEquals("0xaa36a7", tx.getChainId());
        assertEquals("0x1", tx.getMaxPriorityFeePerGas());
        assertEquals("0xa", tx.getMaxFeePerGas());
        assertNull(tx.getGasPrice());
        assertNull(tx.getGas());
        assertNull(tx.getNonce());
        assertSignedEip1559Gas(BigInteger.valueOf(gas));
    }

    @Test
    void explicitEip1559GasDoesNotEstimateOrFetchGasPrice() throws Exception {
        prepareEip1559Submission();

        assertSame(transactionReceipt, sendFundsEip1559(Transfer.GAS_LIMIT));

        verify(web3j, never()).ethEstimateGas(any());
        verify(web3j, never()).ethGasPrice();
        assertSignedEip1559Gas(Transfer.GAS_LIMIT);
    }

    @Test
    void eip1559EstimationRpcErrorPreservesDetailsWithoutSending() throws Exception {
        EthEstimateGas estimate = new EthEstimateGas();
        Response.Error error = new Response.Error(-32000, "insufficient funds");
        error.setData("0xdead");
        estimate.setError(error);
        when(estimateRequest.send()).thenReturn(estimate);

        JsonRpcError failure = assertThrows(JsonRpcError.class, () -> sendFundsEip1559(null));

        assertEquals(error.getCode(), failure.getCode());
        assertEquals(error.getMessage(), failure.getMessage());
        assertEquals(error.getData(), failure.getData());
        verify(web3j, never()).ethSendRawTransaction(anyString());
    }

    @Test
    void eip1559EstimationTransportFailureDoesNotSend() throws Exception {
        IOException error = new IOException("connection lost");
        when(estimateRequest.send()).thenThrow(error);

        assertSame(error, assertThrows(IOException.class, () -> sendFundsEip1559(null)));
        verify(web3j, never()).ethSendRawTransaction(anyString());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0x0"})
    void missingOrZeroEip1559EstimateDoesNotSend(String gas) throws Exception {
        EthEstimateGas estimate = new EthEstimateGas();
        estimate.setResult(gas);
        when(estimateRequest.send()).thenReturn(estimate);

        assertThrows(IOException.class, () -> sendFundsEip1559(null));
        verify(web3j, never()).ethSendRawTransaction(anyString());
    }

    @SuppressWarnings("unchecked")
    private void prepareEip1559Submission() throws Exception {
        when(web3j.ethSendRawTransaction(anyString()))
                .thenAnswer(
                        invocation -> {
                            EthSendTransaction sent = new EthSendTransaction();
                            sent.setResult(Hash.sha3((String) invocation.getArgument(0)));
                            Request request = mock(Request.class);
                            when(request.send()).thenReturn(sent);
                            return request;
                        });
        EthGetTransactionReceipt receipt = new EthGetTransactionReceipt();
        receipt.setResult(transactionReceipt);
        Request request = mock(Request.class);
        when(request.send()).thenReturn(receipt);
        when(web3j.ethGetTransactionReceipt(anyString())).thenReturn(request);
    }

    private TransactionReceipt sendFundsEip1559(BigInteger gasLimit) throws Exception {
        return Transfer.sendFundsEIP1559(
                        web3j,
                        SampleKeys.CREDENTIALS,
                        Numeric.cleanHexPrefix(ADDRESS),
                        BigDecimal.TEN,
                        Convert.Unit.WEI,
                        gasLimit,
                        BigInteger.ONE,
                        BigInteger.TEN)
                .send();
    }

    private void assertSignedEip1559Gas(BigInteger gasLimit) {
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(web3j).ethSendRawTransaction(raw.capture());
        Transaction1559 signed =
                (Transaction1559) TransactionDecoder.decode(raw.getValue()).getTransaction();
        assertEquals(gasLimit, signed.getGasLimit());
        assertEquals(11155111, signed.getChainId());
        assertEquals(ADDRESS, signed.getTo());
        assertEquals(BigInteger.TEN, signed.getValue());
        assertEquals(BigInteger.ONE, signed.getMaxPriorityFeePerGas());
        assertEquals(BigInteger.TEN, signed.getMaxFeePerGas());
    }

    protected TransactionReceipt sendFunds(
            Credentials credentials, String toAddress, BigDecimal value, Convert.Unit unit)
            throws Exception {
        return new Transfer(web3j, getVerifiedTransactionManager(credentials))
                .sendFunds(toAddress, value, unit)
                .send();
    }
}
