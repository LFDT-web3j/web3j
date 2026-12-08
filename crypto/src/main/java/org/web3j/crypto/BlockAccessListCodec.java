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
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.web3j.crypto.BlockAccessList.AccountChanges;
import org.web3j.crypto.BlockAccessList.BalanceChange;
import org.web3j.crypto.BlockAccessList.CodeChange;
import org.web3j.crypto.BlockAccessList.NonceChange;
import org.web3j.crypto.BlockAccessList.SlotChanges;
import org.web3j.crypto.BlockAccessList.StorageChange;
import org.web3j.rlp.RlpDecoder;
import org.web3j.rlp.RlpEncoder;
import org.web3j.rlp.RlpList;
import org.web3j.rlp.RlpString;
import org.web3j.rlp.RlpType;
import org.web3j.utils.Numeric;

/** Canonical EIP-7928 RLP encoding and Keccak-256 commitments. */
public final class BlockAccessListCodec {
    private BlockAccessListCodec() {}

    public static byte[] encode(BlockAccessList accessList) {
        Objects.requireNonNull(accessList, "accessList");
        return RlpEncoder.encode(
                encodeList(accessList.accounts(), BlockAccessListCodec::encodeAccount));
    }

    private static RlpList encodeAccount(AccountChanges account) {
        return new RlpList(
                bytes(account.address()),
                encodeList(account.storageChanges(), BlockAccessListCodec::encodeSlot),
                encodeList(account.storageReads(), RlpString::create),
                encodeList(
                        account.balanceChanges(),
                        change ->
                                new RlpList(
                                        RlpString.create(change.index()),
                                        RlpString.create(change.value()))),
                encodeList(
                        account.nonceChanges(),
                        change ->
                                new RlpList(
                                        RlpString.create(change.index()),
                                        RlpString.create(change.value()))),
                encodeList(
                        account.codeChanges(),
                        change ->
                                new RlpList(
                                        RlpString.create(change.index()), bytes(change.code()))));
    }

    private static RlpList encodeSlot(SlotChanges slot) {
        return new RlpList(
                RlpString.create(slot.key()),
                encodeList(
                        slot.changes(),
                        change ->
                                new RlpList(
                                        RlpString.create(change.index()),
                                        RlpString.create(change.value()))));
    }

    /**
     * Decode one canonical RLP list. Rejects trailing data, non-minimal encodings, invalid field
     * widths/shapes, duplicate entries and incorrect ordering.
     *
     * @throws IllegalArgumentException if the input is not a canonical EIP-7928 block access list
     */
    public static BlockAccessList decode(byte[] encoded) {
        Objects.requireNonNull(encoded, "encoded");
        // Bound nesting and lengths before invoking the general-purpose RLP decoder.
        if (encoded.length == 0 || validateRlp(encoded, 0, encoded.length, 0) != encoded.length) {
            throw new IllegalArgumentException("Expected exactly one RLP item");
        }
        RlpType root = RlpDecoder.decode(encoded).getValues().get(0);
        return new BlockAccessList(decodeList(root, BlockAccessListCodec::account));
    }

    /**
     * Return the 0x-prefixed Keccak-256 hash committed by the block's blockAccessListHash field.
     */
    public static String hash(BlockAccessList accessList) {
        return Numeric.toHexString(Hash.sha3(encode(accessList)));
    }

    /** Compare the canonical commitment with a 32-byte header hash. */
    public static boolean matchesHash(BlockAccessList accessList, String blockAccessListHash) {
        return hash(accessList).equals(BlockAccessList.hex(blockAccessListHash, 32, "hash"));
    }

    private static RlpString bytes(String hex) {
        return RlpString.create(Numeric.hexStringToByteArray(hex));
    }

    private static <T> RlpList encodeList(List<T> values, Function<T, RlpType> encode) {
        return new RlpList(values.stream().map(encode).toList());
    }

    private static AccountChanges account(RlpType value) {
        List<RlpType> fields = tuple(value, 6);
        return new AccountChanges(
                Numeric.toHexString(string(fields.get(0))),
                decodeList(fields.get(1), BlockAccessListCodec::decodeSlot),
                decodeList(fields.get(2), key -> integer(key, 256)),
                decodeList(
                        fields.get(3),
                        change -> {
                            List<RlpType> pair = tuple(change, 2);
                            return new BalanceChange(index(pair.get(0)), integer(pair.get(1), 256));
                        }),
                decodeList(
                        fields.get(4),
                        change -> {
                            List<RlpType> pair = tuple(change, 2);
                            return new NonceChange(index(pair.get(0)), integer(pair.get(1), 64));
                        }),
                decodeList(
                        fields.get(5),
                        change -> {
                            List<RlpType> pair = tuple(change, 2);
                            return new CodeChange(
                                    index(pair.get(0)), Numeric.toHexString(string(pair.get(1))));
                        }));
    }

    private static SlotChanges decodeSlot(RlpType value) {
        List<RlpType> pair = tuple(value, 2);
        return new SlotChanges(
                integer(pair.get(0), 256),
                decodeList(
                        pair.get(1),
                        change -> {
                            List<RlpType> entry = tuple(change, 2);
                            return new StorageChange(
                                    index(entry.get(0)), integer(entry.get(1), 256));
                        }));
    }

    private static List<RlpType> list(RlpType value) {
        if (!(value instanceof RlpList list)) {
            throw new IllegalArgumentException("Expected RLP list");
        }
        return list.getValues();
    }

    private static List<RlpType> tuple(RlpType value, int size) {
        List<RlpType> values = list(value);
        if (values.size() != size) {
            throw new IllegalArgumentException("Expected RLP tuple of " + size + " fields");
        }
        return values;
    }

    private static <T> List<T> decodeList(RlpType value, Function<RlpType, T> decode) {
        return list(value).stream().map(decode).toList();
    }

    private static byte[] string(RlpType value) {
        if (!(value instanceof RlpString string)) {
            throw new IllegalArgumentException("Expected RLP byte string");
        }
        return string.getBytes();
    }

    private static BigInteger integer(RlpType value, int bits) {
        byte[] bytes = string(value);
        if (bytes.length > bits / 8 || (bytes.length > 0 && bytes[0] == 0)) {
            throw new IllegalArgumentException(
                    "Expected canonical unsigned " + bits + "-bit integer");
        }
        return bytes.length == 0 ? BigInteger.ZERO : new BigInteger(1, bytes);
    }

    private static long index(RlpType value) {
        return integer(value, 32).longValueExact();
    }

    // The deepest BAL list is a storage-change tuple (six nested lists). Strictly checking each
    // parent's boundary also prevents the generic decoder from accepting a child that overruns it.
    private static int validateRlp(byte[] data, int offset, int limit, int depth) {
        if (offset >= limit) {
            throw new IllegalArgumentException("Truncated RLP");
        }
        int prefix = Byte.toUnsignedInt(data[offset++]);
        if (prefix < 0x80) {
            return offset;
        }
        boolean list = prefix >= 0xc0;
        int shortBase = list ? 0xc0 : 0x80;
        long length = prefix - shortBase;
        if (length > 55) {
            int lengthBytes = (int) length - 55;
            if (lengthBytes > 4 || lengthBytes > limit - offset || data[offset] == 0) {
                throw new IllegalArgumentException("Invalid RLP length");
            }
            length = 0;
            for (int i = 0; i < lengthBytes; i++) {
                length = (length << 8) | Byte.toUnsignedInt(data[offset++]);
            }
            if (length < 56) {
                throw new IllegalArgumentException("Non-minimal RLP length");
            }
        }
        if (length > limit - offset) {
            throw new IllegalArgumentException("RLP payload exceeds its containing list");
        }
        int end = offset + (int) length;
        if (list) {
            if (depth >= 6) {
                throw new IllegalArgumentException("RLP nesting exceeds the BAL schema");
            }
            while (offset < end) {
                offset = validateRlp(data, offset, end, depth + 1);
            }
        } else if (length == 1 && Byte.toUnsignedInt(data[offset]) < 0x80) {
            throw new IllegalArgumentException("Non-minimal RLP string");
        }
        return end;
    }
}
