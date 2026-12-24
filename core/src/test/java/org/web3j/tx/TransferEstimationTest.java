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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import org.web3j.ens.EnsResolver;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.Response;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthEstimateGas;
import org.web3j.protocol.core.methods.response.EthGasPrice;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.exceptions.JsonRpcError;
import org.web3j.utils.Convert;
import org.web3j.utils.Numeric;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TransferEstimationTest extends ManagedTransactionTester {
    private TransactionManager manager;
    private Transfer transfer;
    private Request estimateRequest;
    private final TransactionReceipt receipt = new TransactionReceipt();
    private static final BigInteger PRICE = BigInteger.valueOf(42);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void prepare() throws Exception {
        manager = mock(TransactionManager.class);
        when(manager.getFromAddress()).thenReturn(ADDRESS);
        when(manager.executeTransaction(any(), any(), any(), any(), any())).thenReturn(receipt);
        transfer = new Transfer(web3j, manager);
        transfer.ensResolver = mock(EnsResolver.class);
        when(transfer.ensResolver.resolve(anyString())).thenReturn(ADDRESS);
        EthGasPrice price = new EthGasPrice();
        price.setResult(Numeric.encodeQuantity(PRICE));
        Request priceRequest = mock(Request.class);
        when(priceRequest.send()).thenReturn(price);
        when(web3j.ethGasPrice()).thenReturn(priceRequest);
        estimateRequest = mock(Request.class);
        when(web3j.ethEstimateGas(any())).thenReturn(estimateRequest);
    }

    @ParameterizedTest
    @ValueSource(longs = {21000, 204600, 2147483648L, 4294967295L})
    void usesFullTransactionAndPreservesUnsignedGas(long gas) throws Exception {
        estimate(Numeric.encodeQuantity(BigInteger.valueOf(gas)));
        assertSame(
                receipt,
                transfer.sendFunds("recipient.eth", BigDecimal.TEN, Convert.Unit.WEI).send());
        ArgumentCaptor<Transaction> capture = ArgumentCaptor.forClass(Transaction.class);
        verify(web3j).ethEstimateGas(capture.capture());
        Transaction tx = capture.getValue();
        assertEquals(ADDRESS, tx.getFrom());
        assertEquals(ADDRESS, tx.getTo());
        assertEquals("0xa", tx.getValue());
        assertEquals("0x2a", tx.getGasPrice());
        assertEquals("0x", tx.getData());
        assertNull(tx.getGas());
        assertNull(tx.getNonce());
        verify(manager)
                .executeTransaction(PRICE, BigInteger.valueOf(gas), ADDRESS, "", BigInteger.TEN);
        verify(transfer.ensResolver).resolve("recipient.eth");
    }

    @Test
    void estimatesZeroValueWithoutChangingTheValue() throws Exception {
        estimate("0x5208");
        transfer.sendFunds(ADDRESS, BigDecimal.ZERO, Convert.Unit.WEI).send();
        verify(manager)
                .executeTransaction(PRICE, BigInteger.valueOf(21000), ADDRESS, "", BigInteger.ZERO);
    }

    @Test
    void prefixesResolvedRecipientForEstimationWithoutChangingTransactionManagerInput()
            throws Exception {
        String prefixless = Numeric.cleanHexPrefix(ADDRESS);
        when(transfer.ensResolver.resolve(prefixless)).thenReturn(prefixless);
        estimate("0x5208");

        assertSame(
                receipt, transfer.sendFunds(prefixless, BigDecimal.ONE, Convert.Unit.WEI).send());

        ArgumentCaptor<Transaction> capture = ArgumentCaptor.forClass(Transaction.class);
        verify(web3j).ethEstimateGas(capture.capture());
        assertEquals(ADDRESS, capture.getValue().getTo());
        verify(manager)
                .executeTransaction(
                        PRICE, BigInteger.valueOf(21000), prefixless, "", BigInteger.ONE);
    }

    @Test
    void rejectsNullResolvedRecipientBeforeEstimatingOrSending() throws Exception {
        when(transfer.ensResolver.resolve(ADDRESS)).thenReturn(null);
        estimate("0xcf08");

        assertThrows(
                IllegalArgumentException.class,
                () -> transfer.sendFunds(ADDRESS, BigDecimal.ONE, Convert.Unit.WEI).send());

        verify(web3j, never()).ethEstimateGas(any());
        verifyNoInteractions(estimateRequest, manager);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", ".", " . "})
    void rejectsMissingRecipientsWithEstimatedOrExplicitGas(String recipient) throws Exception {
        transfer.ensResolver = new EnsResolver(web3j);
        estimate("0xcf08");

        assertThrows(
                IllegalArgumentException.class,
                () -> transfer.sendFunds(recipient, BigDecimal.ONE, Convert.Unit.WEI).send());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        transfer.sendFunds(
                                        recipient,
                                        BigDecimal.ONE,
                                        Convert.Unit.WEI,
                                        PRICE,
                                        BigInteger.valueOf(100000))
                                .send());

        verify(web3j, never()).ethEstimateGas(any());
        verifyNoInteractions(estimateRequest, manager);
    }

    @Test
    void explicitGasDoesNotEstimateOrFetchGasPrice() throws Exception {
        transfer.sendFunds(
                        ADDRESS,
                        BigDecimal.ONE,
                        Convert.Unit.WEI,
                        PRICE,
                        BigInteger.valueOf(300000))
                .send();
        verifyNoInteractions(web3j);
        verify(manager)
                .executeTransaction(PRICE, BigInteger.valueOf(300000), ADDRESS, "", BigInteger.ONE);
    }

    @Test
    void estimationRpcErrorPreservesCodeMessageAndDataWithoutSending() throws Exception {
        EthEstimateGas result = new EthEstimateGas();
        Response.Error error = new Response.Error(-32000, "insufficient funds");
        error.setData("0xdead");
        result.setError(error);
        when(estimateRequest.send()).thenReturn(result);
        JsonRpcError failure =
                assertThrows(
                        JsonRpcError.class,
                        () -> transfer.sendFunds(ADDRESS, BigDecimal.ONE, Convert.Unit.WEI).send());
        assertEquals(error.getCode(), failure.getCode());
        assertEquals(error.getMessage(), failure.getMessage());
        assertEquals(error.getData(), failure.getData());
        verify(manager, never()).executeTransaction(any(), any(), any(), any(), any());
    }

    @Test
    void transportFailureDoesNotFallBackTo21000OrSend() throws Exception {
        IOException error = new IOException("connection lost");
        when(estimateRequest.send()).thenThrow(error);
        assertSame(
                error,
                assertThrows(
                        IOException.class,
                        () ->
                                transfer.sendFunds(ADDRESS, BigDecimal.ONE, Convert.Unit.WEI)
                                        .send()));
        verify(manager, never()).executeTransaction(any(), any(), any(), any(), any());
    }

    @Test
    void missingOrZeroEstimateDoesNotSend() throws Exception {
        for (String gas : new String[] {null, "0x0"}) {
            estimate(gas);
            assertThrows(
                    IOException.class,
                    () -> transfer.sendFunds(ADDRESS, BigDecimal.ONE, Convert.Unit.WEI).send());
        }
        verify(manager, never()).executeTransaction(any(), any(), any(), any(), any());
    }

    private void estimate(String gas) throws Exception {
        EthEstimateGas result = new EthEstimateGas();
        result.setResult(gas);
        when(estimateRequest.send()).thenReturn(result);
    }
}
