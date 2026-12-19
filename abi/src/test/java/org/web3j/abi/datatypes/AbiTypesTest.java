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
package org.web3j.abi.datatypes;

import org.junit.jupiter.api.Test;

import org.web3j.abi.datatypes.generated.Bytes1;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Int16;
import org.web3j.abi.datatypes.generated.Int256;
import org.web3j.abi.datatypes.generated.Int8;
import org.web3j.abi.datatypes.generated.Uint16;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.abi.datatypes.generated.Uint32;
import org.web3j.abi.datatypes.generated.Uint8;
import org.web3j.abi.datatypes.primitive.Byte;
import org.web3j.abi.datatypes.primitive.Char;
import org.web3j.abi.datatypes.primitive.Double;
import org.web3j.abi.datatypes.primitive.Float;
import org.web3j.abi.datatypes.primitive.Int;
import org.web3j.abi.datatypes.primitive.Long;
import org.web3j.abi.datatypes.primitive.Short;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class AbiTypesTest {

    @Test
    public void testGetStandardTypesWithoutPrimitives() {
        assertEquals(Address.class, AbiTypes.getType("address"));
        assertEquals(Bool.class, AbiTypes.getType("bool"));
        assertEquals(Bool.class, AbiTypes.getType("boolean"));
        assertEquals(Utf8String.class, AbiTypes.getType("string"));
        assertEquals(DynamicBytes.class, AbiTypes.getType("bytes"));
        assertEquals(Byte.class, AbiTypes.getType("byte"));
        assertEquals(Char.class, AbiTypes.getType("char"));
        assertEquals(Double.class, AbiTypes.getType("double"));
        assertEquals(Float.class, AbiTypes.getType("float"));
        assertEquals(Uint.class, AbiTypes.getType("uint"));
        assertEquals(org.web3j.abi.datatypes.Int.class, AbiTypes.getType("int"));
        assertEquals(Long.class, AbiTypes.getType("long"));
        assertEquals(Short.class, AbiTypes.getType("short"));
    }

    @Test
    public void testGetNumericTypesWithoutPrimitives() {
        assertEquals(Uint8.class, AbiTypes.getType("uint8"));
        assertEquals(Uint16.class, AbiTypes.getType("uint16"));
        assertEquals(Uint32.class, AbiTypes.getType("uint32"));
        assertEquals(Uint256.class, AbiTypes.getType("uint256"));

        assertEquals(Int8.class, AbiTypes.getType("int8"));
        assertEquals(Int16.class, AbiTypes.getType("int16"));
        assertEquals(Int256.class, AbiTypes.getType("int256"));
    }

    @Test
    public void testGetBytesTypes() {
        assertEquals(Bytes1.class, AbiTypes.getType("bytes1"));
        assertEquals(Bytes32.class, AbiTypes.getType("bytes32"));
    }

    @Test
    public void testGetTypesWithPrimitives() {
        assertEquals(Short.class, AbiTypes.getType("int8", true));
        assertEquals(Int.class, AbiTypes.getType("uint16", true));
        assertEquals(Int.class, AbiTypes.getType("int16", true));
        assertEquals(Int.class, AbiTypes.getType("uint24", true));
        assertEquals(Int.class, AbiTypes.getType("int24", true));
        assertEquals(Long.class, AbiTypes.getType("uint32", true));
        assertEquals(Int.class, AbiTypes.getType("int32", true));
        assertEquals(Long.class, AbiTypes.getType("uint40", true));
        assertEquals(Long.class, AbiTypes.getType("int40", true));
        assertEquals(Long.class, AbiTypes.getType("uint48", true));
        assertEquals(Long.class, AbiTypes.getType("int48", true));
        assertEquals(Long.class, AbiTypes.getType("uint56", true));
        assertEquals(Long.class, AbiTypes.getType("int56", true));
        assertEquals(Long.class, AbiTypes.getType("int64", true));
    }

    @Test
    public void testClassForNameFallback() {
        assertEquals(Address.class, AbiTypes.getType("org.web3j.abi.datatypes.Address"));
    }

    @Test
    public void testInvalidTypeThrowsUnsupportedOperationException() {
        assertThrows(UnsupportedOperationException.class, () -> AbiTypes.getType("invalid_type"));

        assertThrows(UnsupportedOperationException.class, () -> AbiTypes.getType("bytes33"));

        assertThrows(UnsupportedOperationException.class, () -> AbiTypes.getType("uint512"));
    }

    @Test
    public void testGetTypeAString() {
        assertEquals("string", AbiTypes.getTypeAString(Utf8String.class));
        assertEquals("bytes", AbiTypes.getTypeAString(DynamicBytes.class));
        assertEquals("address", AbiTypes.getTypeAString(Address.class));
        assertEquals("bool", AbiTypes.getTypeAString(Bool.class));
        assertEquals("uint256", AbiTypes.getTypeAString(Uint256.class));
    }
}
