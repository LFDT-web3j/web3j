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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.web3j.crypto.BlockAccessList.AccountChanges;
import org.web3j.crypto.BlockAccessList.BalanceChange;
import org.web3j.crypto.BlockAccessList.CodeChange;
import org.web3j.crypto.BlockAccessList.NonceChange;
import org.web3j.crypto.BlockAccessList.SlotChanges;
import org.web3j.crypto.BlockAccessList.StorageChange;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.*;

class BlockAccessListTest {
    static final String ADDRESS = "0x000000000000000000000000000000000000000a";

    static AccountChanges readOnly(String address) {
        return new AccountChanges(address, List.of(), List.of(), List.of(), List.of(), List.of());
    }

    @Test
    void retainsReadOnlyAccountsAndCopiesLists() {
        var reads = new ArrayList<>(List.of(ZERO));
        var changes = new ArrayList<>(List.of(new StorageChange(0, ZERO)));
        var slots = new ArrayList<>(List.of(new SlotChanges(ONE, changes)));
        var accounts =
                new ArrayList<>(
                        List.of(
                                new AccountChanges(
                                        ADDRESS, slots, reads, List.of(), List.of(), List.of())));
        var bal = new BlockAccessList(accounts);
        changes.clear();
        slots.clear();
        reads.clear();
        accounts.clear();
        assertEquals(ONE, bal.accounts().get(0).storageChanges().get(0).key());
        assertEquals(
                List.of(new StorageChange(0, ZERO)),
                bal.accounts().get(0).storageChanges().get(0).changes());
        assertEquals(List.of(ZERO), bal.accounts().get(0).storageReads());
        assertThrows(UnsupportedOperationException.class, () -> bal.accounts().clear());
        assertThrows(
                UnsupportedOperationException.class,
                () -> bal.accounts().get(0).storageReads().clear());
        assertEquals(1, new BlockAccessList(List.of(readOnly(ADDRESS))).accounts().size());
    }

    @Test
    void rejectsDuplicateOrUnsortedAccountsAndNormalizesAddressCase() {
        var first = readOnly(ADDRESS);
        var second = readOnly("0x000000000000000000000000000000000000000b");
        assertEquals(first, readOnly("0x000000000000000000000000000000000000000A"));
        assertThrows(
                IllegalArgumentException.class, () -> new BlockAccessList(List.of(first, first)));
        assertThrows(
                IllegalArgumentException.class, () -> new BlockAccessList(List.of(second, first)));
    }

    @Test
    void rejectsInvalidStorageOrderingAndOverlap() {
        var first = new SlotChanges(ZERO, List.of(new StorageChange(1, ONE)));
        var second = new SlotChanges(ONE, List.of(new StorageChange(1, ONE)));
        for (var slots : List.of(List.of(first, first), List.of(second, first))) {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS, slots, List.of(), List.of(), List.of(), List.of()));
        }
        for (var reads : List.of(List.of(ONE, ZERO), List.of(ONE, ONE))) {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS, List.of(), reads, List.of(), List.of(), List.of()));
        }
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new AccountChanges(
                                ADDRESS,
                                List.of(first),
                                List.of(ZERO),
                                List.of(),
                                List.of(),
                                List.of()));
        assertThrows(IllegalArgumentException.class, () -> new SlotChanges(ZERO, List.of()));
    }

    @Test
    void rejectsDuplicateAndDescendingChangeIndicesForEveryChangeType() {
        for (long next : new long[] {0, 1}) {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new SlotChanges(
                                    ZERO,
                                    List.of(
                                            new StorageChange(1, ONE),
                                            new StorageChange(next, ZERO))));
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS,
                                    List.of(),
                                    List.of(),
                                    List.of(
                                            new BalanceChange(1, ONE),
                                            new BalanceChange(next, ZERO)),
                                    List.of(),
                                    List.of()));
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS,
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    List.of(new NonceChange(1, ONE), new NonceChange(next, ZERO)),
                                    List.of()));
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS,
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    List.of(),
                                    List.of(
                                            new CodeChange(1, "0x"),
                                            new CodeChange(next, "0x00"))));
        }
    }

    @Test
    void enforcesUnsignedWidths() {
        for (long index : new long[] {-1, 0x1_0000_0000L}) {
            assertThrows(IllegalArgumentException.class, () -> new StorageChange(index, ZERO));
            assertThrows(IllegalArgumentException.class, () -> new BalanceChange(index, ZERO));
            assertThrows(IllegalArgumentException.class, () -> new NonceChange(index, ZERO));
            assertThrows(IllegalArgumentException.class, () -> new CodeChange(index, "0x"));
        }
        for (BigInteger value : List.of(ONE.negate(), ONE.shiftLeft(256))) {
            assertThrows(IllegalArgumentException.class, () -> new StorageChange(0, value));
            assertThrows(IllegalArgumentException.class, () -> new BalanceChange(0, value));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new SlotChanges(value, List.of(new StorageChange(0, ZERO))));
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            new AccountChanges(
                                    ADDRESS,
                                    List.of(),
                                    List.of(value),
                                    List.of(),
                                    List.of(),
                                    List.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> new NonceChange(0, ONE.shiftLeft(64)));
        assertThrows(IllegalArgumentException.class, () -> new NonceChange(0, ONE.negate()));
    }

    @Test
    void rejectsInvalidHexWithoutPaddingOrTruncation() {
        for (String value : List.of("0x", ADDRESS + "00", ADDRESS.substring(2), "0xgg")) {
            assertThrows(IllegalArgumentException.class, () -> readOnly(value));
        }
        for (String value : List.of("0x0", "deadbeef", "0xgg", "0x-1")) {
            assertThrows(IllegalArgumentException.class, () -> new CodeChange(1, value));
        }
        assertEquals("0xdead", new CodeChange(1, "0xDEAD").code());
        assertThrows(NullPointerException.class, () -> new StorageChange(0, null));
        assertThrows(NullPointerException.class, () -> new BlockAccessList(null));
    }
}
