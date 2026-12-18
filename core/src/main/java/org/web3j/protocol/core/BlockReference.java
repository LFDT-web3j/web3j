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
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import com.fasterxml.jackson.annotation.JsonValue;

import org.web3j.utils.Numeric;

/**
 * An immutable EIP-1898 block object for RPC methods explicitly accepting it. Unlike a block tag, a
 * hash reference can require membership in the canonical chain.
 */
public final class BlockReference {
    private final Map<String, Object> value;

    private BlockReference(Map<String, Object> value) {
        this.value = Collections.unmodifiableMap(new TreeMap<>(value));
    }

    public static BlockReference byNumber(BigInteger number) {
        Objects.requireNonNull(number, "number");
        if (number.signum() < 0)
            throw new IllegalArgumentException("Block number must be nonnegative");
        return new BlockReference(Map.of("blockNumber", Numeric.encodeQuantity(number)));
    }

    /** Leave requireCanonical unspecified, using the server's false default. */
    public static BlockReference byHash(String hash) {
        validateHash(hash);
        return new BlockReference(Map.of("blockHash", hash));
    }

    public static BlockReference byHash(String hash, boolean requireCanonical) {
        validateHash(hash);
        return new BlockReference(Map.of("blockHash", hash, "requireCanonical", requireCanonical));
    }

    private static void validateHash(String hash) {
        Objects.requireNonNull(hash, "hash");
        if (!hash.matches("0x[0-9a-fA-F]{64}"))
            throw new IllegalArgumentException("Block hash must be 32 bytes of 0x-prefixed hex");
    }

    @JsonValue
    public Map<String, Object> getValue() {
        return value;
    }
}
