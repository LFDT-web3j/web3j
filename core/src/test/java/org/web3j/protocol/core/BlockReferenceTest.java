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

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class BlockReferenceTest {
    @Test
    void zeroAndLargeNumbersUseUnsignedQuantities() {
        assertEquals("0x0", BlockReference.byNumber(BigInteger.ZERO).getValue().get("blockNumber"));
        assertEquals(
                "0x8000000000000000",
                BlockReference.byNumber(BigInteger.ONE.shiftLeft(63))
                        .getValue()
                        .get("blockNumber"));
        assertThrows(
                IllegalArgumentException.class,
                () -> BlockReference.byNumber(BigInteger.valueOf(-1)));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "latest",
                "0x1234",
                "ab",
                "0xgg00000000000000000000000000000000000000000000000000000000000000"
            })
    void rejectsInvalidHash(String hash) {
        assertThrows(IllegalArgumentException.class, () -> BlockReference.byHash(hash));
        assertThrows(IllegalArgumentException.class, () -> BlockReference.byHash(hash, true));
    }

    @Test
    void referenceCannotBeMutatedAfterRequestCreation() {
        var reference = BlockReference.byHash("0x" + "ab".repeat(32), true);
        assertThrows(
                UnsupportedOperationException.class,
                () -> reference.getValue().put("requireCanonical", false));
    }
}
