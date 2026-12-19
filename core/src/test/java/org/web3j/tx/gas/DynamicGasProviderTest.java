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
package org.web3j.tx.gas;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.Request;
import org.web3j.protocol.core.Response;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthEstimateGas;
import org.web3j.protocol.core.methods.response.EthGasPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
public class DynamicGasProviderTest {

    private Web3j web3j;
    private Request<?, EthGasPrice> gasPriceRequest;
    private Request<?, EthEstimateGas> estimateGasRequest;

    @BeforeEach
    public void setUp() {
        web3j = mock(Web3j.class);
        gasPriceRequest = mock(Request.class);
        estimateGasRequest = mock(Request.class);

        when(web3j.ethGasPrice()).thenReturn((Request) gasPriceRequest);
        when(web3j.ethEstimateGas(any(Transaction.class))).thenReturn((Request) estimateGasRequest);
    }

    @Test
    public void testDefaultConstructorAndGasPrice() throws Exception {
        EthGasPrice ethGasPrice = mock(EthGasPrice.class);
        when(ethGasPrice.hasError()).thenReturn(false);
        when(ethGasPrice.getGasPrice()).thenReturn(BigInteger.valueOf(20_000_000_000L));
        when(gasPriceRequest.send()).thenReturn(ethGasPrice);

        DynamicGasProvider provider = new DynamicGasProvider(web3j);

        assertEquals(BigInteger.valueOf(20_000_000_000L), provider.getGasPrice());
    }

    @Test
    public void testPriorityGasPriceMultipliers() throws Exception {
        EthGasPrice ethGasPrice = mock(EthGasPrice.class);
        when(ethGasPrice.hasError()).thenReturn(false);
        when(ethGasPrice.getGasPrice()).thenReturn(BigInteger.valueOf(100L));
        when(gasPriceRequest.send()).thenReturn(ethGasPrice);

        DynamicGasProvider fastProvider =
                new DynamicGasProvider(web3j, PriorityGasProvider.Priority.FAST);
        assertEquals(BigInteger.valueOf(200L), fastProvider.getGasPrice());

        DynamicGasProvider slowProvider =
                new DynamicGasProvider(web3j, PriorityGasProvider.Priority.SLOW);
        assertEquals(BigInteger.valueOf(50L), slowProvider.getGasPrice());

        DynamicGasProvider customProvider =
                new DynamicGasProvider(
                        web3j, PriorityGasProvider.Priority.CUSTOM, new BigDecimal("1.5"));
        assertEquals(BigInteger.valueOf(150L), customProvider.getGasPrice());
    }

    @Test
    public void testCustomPriorityInvalidMultiplierThrows() throws Exception {
        EthGasPrice ethGasPrice = mock(EthGasPrice.class);
        when(ethGasPrice.hasError()).thenReturn(false);
        when(ethGasPrice.getGasPrice()).thenReturn(BigInteger.valueOf(100L));
        when(gasPriceRequest.send()).thenReturn(ethGasPrice);

        DynamicGasProvider nullMultiplier =
                new DynamicGasProvider(web3j, PriorityGasProvider.Priority.CUSTOM, null);
        assertThrows(IllegalArgumentException.class, nullMultiplier::getGasPrice);

        DynamicGasProvider zeroMultiplier =
                new DynamicGasProvider(web3j, PriorityGasProvider.Priority.CUSTOM, BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, zeroMultiplier::getGasPrice);

        DynamicGasProvider negativeMultiplier =
                new DynamicGasProvider(
                        web3j, PriorityGasProvider.Priority.CUSTOM, new BigDecimal("-1.0"));
        assertThrows(IllegalArgumentException.class, negativeMultiplier::getGasPrice);
    }

    @Test
    public void testGetAndSetGasLimit() {
        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        assertEquals(BigInteger.valueOf(9_000_000L), provider.getGasLimit());

        provider.setMaxGasLimit(BigInteger.valueOf(12_000_000L));
        assertEquals(BigInteger.valueOf(12_000_000L), provider.getGasLimit());
    }

    @Test
    public void testGetGasLimitWithTransactionSuccess() throws Exception {
        Transaction transaction = Transaction.createEthCallTransaction("0xfrom", "0xto", "0x");
        EthEstimateGas ethEstimateGas = mock(EthEstimateGas.class);
        when(ethEstimateGas.hasError()).thenReturn(false);
        when(ethEstimateGas.getAmountUsed()).thenReturn(BigInteger.valueOf(45_000L));
        when(estimateGasRequest.send()).thenReturn(ethEstimateGas);

        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        BigInteger estimated = provider.getGasLimit(transaction);

        assertEquals(BigInteger.valueOf(45_000L), estimated);
    }

    @Test
    public void testGetGasLimitWithTransactionError() throws Exception {
        Transaction transaction = Transaction.createEthCallTransaction("0xfrom", "0xto", "0x");
        EthEstimateGas ethEstimateGas = mock(EthEstimateGas.class);
        Response.Error error = new Response.Error(-32000, "execution reverted: out of gas");
        when(ethEstimateGas.hasError()).thenReturn(true);
        when(ethEstimateGas.getError()).thenReturn(error);
        when(estimateGasRequest.send()).thenReturn(ethEstimateGas);

        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        RuntimeException ex =
                assertThrows(RuntimeException.class, () -> provider.getGasLimit(transaction));
        assertTrue(ex.getMessage().contains("Failed to estimate gas limit"));
        assertNotNull(ex.getCause());
        assertTrue(ex.getCause().getMessage().contains("execution reverted: out of gas"));
    }

    @Test
    public void testGetGasLimitWithTransactionNetworkFailure() throws Exception {
        Transaction transaction = Transaction.createEthCallTransaction("0xfrom", "0xto", "0x");
        when(estimateGasRequest.send()).thenThrow(new IOException("Connection reset"));

        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        RuntimeException ex =
                assertThrows(RuntimeException.class, () -> provider.getGasLimit(transaction));
        assertTrue(ex.getMessage().contains("Failed to estimate gas limit"));
        assertTrue(ex.getCause() instanceof IOException);
    }

    @Test
    public void testFetchGasPriceRpcError() throws Exception {
        EthGasPrice ethGasPrice = mock(EthGasPrice.class);
        Response.Error error = new Response.Error(-32000, "node syncing");
        when(ethGasPrice.hasError()).thenReturn(true);
        when(ethGasPrice.getError()).thenReturn(error);
        when(gasPriceRequest.send()).thenReturn(ethGasPrice);

        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        RuntimeException ex = assertThrows(RuntimeException.class, provider::getGasPrice);
        assertTrue(ex.getMessage().contains("Failed to fetch gas price"));
        assertNotNull(ex.getCause());
        assertTrue(ex.getCause().getMessage().contains("node syncing"));
    }

    @Test
    public void testFetchGasPriceNetworkFailure() throws Exception {
        when(gasPriceRequest.send()).thenThrow(new IOException("Timeout"));

        DynamicGasProvider provider = new DynamicGasProvider(web3j);
        RuntimeException ex = assertThrows(RuntimeException.class, provider::getGasPrice);
        assertTrue(ex.getMessage().contains("Failed to fetch gas price"));
        assertTrue(ex.getCause() instanceof IOException);
    }
}
