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
package org.web3j.protocol;

import java.math.BigInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.http.HttpService;

class HeaderRequestTest extends RequestTester {
    private Web3j web3j;

    @Override
    protected void initWeb3Client(HttpService httpService) {
        web3j = Web3j.build(httpService);
    }

    @AfterEach
    void shutdown() {
        web3j.shutdown();
    }

    @ParameterizedTest
    @EnumSource(
            value = DefaultBlockParameterName.class,
            names = {"LATEST", "EARLIEST", "PENDING", "SAFE", "FINALIZED"})
    void sendsHeaderTagWithoutTransactionFlag(DefaultBlockParameterName tag) throws Exception {
        web3j.ethGetHeaderByNumber(tag).send();
        verifyHeader("eth_getHeaderByNumber", tag.getValue());
    }

    @Test
    void sendsHeaderNumber() throws Exception {
        web3j.ethGetHeaderByNumber(DefaultBlockParameter.valueOf(BigInteger.valueOf(1234))).send();
        verifyHeader("eth_getHeaderByNumber", "0x4d2");
    }

    @Test
    void sendsHeaderHash() throws Exception {
        String hash = "0x" + "ab".repeat(32);
        web3j.ethGetHeaderByHash(hash).send();
        verifyHeader("eth_getHeaderByHash", hash);
    }

    private void verifyHeader(String method, String block) throws Exception {
        verifyResult(
                "{\"jsonrpc\":\"2.0\",\"method\":\""
                        + method
                        + "\",\"params\":[\""
                        + block
                        + "\"],\"id\":1}");
    }
}
