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
package org.web3j.crypto;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Immutable EIP-7928 block access list in canonical order.
 *
 * <p>Constructors validate widths, ordering and uniqueness without sorting input. This does not
 * validate execution semantics, the block gas limit or indices against a block's transaction count.
 * Indices are unsigned 32-bit values: zero denotes pre-execution, transactions use 1..n, and n+1
 * denotes post-execution. Storage keys and values are unsigned integers, even though JSON-RPC
 * represents them as 32-byte hex strings.
 *
 * @param accounts accounts in strictly ascending address order
 */
public record BlockAccessList(List<AccountChanges> accounts) {
    public BlockAccessList {
        accounts = ordered(accounts, AccountChanges::address, "accounts");
    }

    /** An accessed account, including accounts with no changes. All lists are required. */
    public record AccountChanges(
            String address,
            List<SlotChanges> storageChanges,
            List<BigInteger> storageReads,
            List<BalanceChange> balanceChanges,
            List<NonceChange> nonceChanges,
            List<CodeChange> codeChanges) {
        public AccountChanges {
            address = hex(address, 20, "address");
            storageChanges = ordered(storageChanges, SlotChanges::key, "storageChanges");
            storageReads = ordered(storageReads, Function.identity(), "storageReads");
            storageReads.forEach(key -> unsigned(key, 256, "storage read"));
            balanceChanges = ordered(balanceChanges, BalanceChange::index, "balanceChanges");
            nonceChanges = ordered(nonceChanges, NonceChange::index, "nonceChanges");
            codeChanges = ordered(codeChanges, CodeChange::index, "codeChanges");
            var readKeys = new HashSet<>(storageReads);
            for (SlotChanges slot : storageChanges) {
                if (readKeys.contains(slot.key())) {
                    throw new IllegalArgumentException(
                            "A storage key cannot appear in both storageChanges and storageReads");
                }
            }
        }
    }

    /** A written storage key and its nonempty, ordered list of changes. */
    public record SlotChanges(BigInteger key, List<StorageChange> changes) {
        public SlotChanges {
            unsigned(key, 256, "storage key");
            changes = ordered(changes, StorageChange::index, "storage changes");
            if (changes.isEmpty()) {
                throw new IllegalArgumentException("A written slot must contain a change");
            }
        }
    }

    /** Storage value after the indicated block access. Zero represents clearing a slot. */
    public record StorageChange(long index, BigInteger value) {
        public StorageChange {
            checkIndex(index);
            unsigned(value, 256, "storage value");
        }
    }

    /** Balance after the indicated block access, in wei. */
    public record BalanceChange(long index, BigInteger value) {
        public BalanceChange {
            checkIndex(index);
            unsigned(value, 256, "balance");
        }
    }

    /** Unsigned 64-bit nonce after the indicated block access. */
    public record NonceChange(long index, BigInteger value) {
        public NonceChange {
            checkIndex(index);
            unsigned(value, 64, "nonce");
        }
    }

    /** Bytecode after the indicated block access; {@code 0x} represents empty code. */
    public record CodeChange(long index, String code) {
        public CodeChange {
            checkIndex(index);
            code = hex(code, -1, "code");
        }
    }

    private static void checkIndex(long index) {
        if (index < 0 || index > 0xffff_ffffL) {
            throw new IllegalArgumentException(
                    "Block access index must be an unsigned 32-bit value");
        }
    }

    private static void unsigned(BigInteger value, int bits, String field) {
        Objects.requireNonNull(value, field);
        if (value.signum() < 0 || value.bitLength() > bits) {
            throw new IllegalArgumentException(
                    field + " must be an unsigned " + bits + "-bit value");
        }
    }

    static String hex(String value, int bytes, String field) {
        Objects.requireNonNull(value, field);
        if (!value.matches("0x[0-9a-fA-F]*")
                || value.length() % 2 != 0
                || (bytes >= 0 && value.length() != 2 + bytes * 2)) {
            throw new IllegalArgumentException(
                    field
                            + " must be 0x-prefixed hex"
                            + (bytes < 0 ? " bytes" : " of exactly " + bytes + " bytes"));
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private static <T, K extends Comparable<? super K>> List<T> ordered(
            List<T> values, Function<T, K> key, String field) {
        List<T> copy = List.copyOf(values);
        for (int i = 1; i < copy.size(); i++) {
            if (key.apply(copy.get(i - 1)).compareTo(key.apply(copy.get(i))) >= 0) {
                throw new IllegalArgumentException(
                        field + " must be strictly ascending and unique");
            }
        }
        return copy;
    }
}
