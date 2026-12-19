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
package org.web3j.protocol.exceptions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ClientConnectionExceptionTest {

    @Test
    public void testConstructorWithMessageOnly() {
        ClientConnectionException exception = new ClientConnectionException("Connection refused");

        assertEquals("Connection refused", exception.getMessage());
        assertNull(exception.getCode());
        assertTrue(exception instanceof RuntimeException);
    }

    @Test
    public void testConstructorWithCodeAndMessage() {
        ClientConnectionException exception =
                new ClientConnectionException(429, "Too Many Requests");

        assertEquals("Too Many Requests", exception.getMessage());
        assertEquals(429, exception.getCode());
    }

    @Test
    public void testConstructorWithNullCode() {
        ClientConnectionException exception =
                new ClientConnectionException(null, "Gateway Timeout");

        assertEquals("Gateway Timeout", exception.getMessage());
        assertNull(exception.getCode());
    }
}
