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
package org.web3j.protocol.core;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.web3j.protocol.http.HttpService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BatchPrecisionTest {

    static class BalanceResponse extends Response<BigDecimal> {}

    static class UntypedResponse extends Response<Object> {}

    private HttpService serviceReturning(String json) {
        return new HttpService(true) {
            @Override
            protected InputStream performIO(String payload) {
                return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
            }
        };
    }

    @Test
    void preservesDecimalResultInBatch() throws Exception {
        String json = "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":209338520.59559551}";
        HttpService service = serviceReturning("[" + json + "]");
        Request<?, BalanceResponse> request =
                new Request<>("balance", List.of(), service, BalanceResponse.class);
        request.setId(1);

        BatchResponse batch = new BatchRequest(service).add(request).send();

        assertEquals(new BigDecimal("209338520.59559551"), batch.getResponses().get(0).getResult());
        assertEquals(
                serviceReturning(json).send(request, BalanceResponse.class).getResult(),
                batch.getResponses().get(0).getResult());
    }

    @Test
    void preservesMixedBatchResultsAndErrors() throws Exception {
        String json =
                """
                [
                  {"id":1,"result":42},
                  {"id":2,"result":1.25},
                  {"id":3,"result":null},
                  {"id":4,"error":{"code":-32601,"message":"Method not found"}},
                  {"id":5,"result":"0x2a"}
                ]
                """;
        HttpService service = serviceReturning(json);
        BatchRequest batch = new BatchRequest(service);
        for (int id = 1; id <= 5; id++) {
            Request<?, UntypedResponse> request =
                    new Request<>("example", List.of(), service, UntypedResponse.class);
            request.setId(id);
            batch.add(request);
        }

        var responses = batch.send().getResponses();

        assertEquals(42, responses.get(0).getResult());
        assertEquals(1.25, responses.get(1).getResult());
        assertNull(responses.get(2).getResult());
        assertEquals(-32601, responses.get(3).getError().getCode());
        assertEquals("Method not found", responses.get(3).getError().getMessage());
        assertEquals("0x2a", responses.get(4).getResult());
        assertEquals(json, responses.get(4).getRawResponse());
    }
}
