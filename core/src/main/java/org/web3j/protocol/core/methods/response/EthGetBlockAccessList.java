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
package org.web3j.protocol.core.methods.response;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.web3j.crypto.BlockAccessList;
import org.web3j.crypto.BlockAccessList.AccountChanges;
import org.web3j.crypto.BlockAccessList.BalanceChange;
import org.web3j.crypto.BlockAccessList.CodeChange;
import org.web3j.crypto.BlockAccessList.NonceChange;
import org.web3j.crypto.BlockAccessList.SlotChanges;
import org.web3j.crypto.BlockAccessList.StorageChange;
import org.web3j.protocol.core.Response;

/**
 * eth_getBlockAccessList response. An empty list is a valid result; null denotes an unknown block
 * or the pending tag. Inspect {@link #hasError()} for pre-fork (-32001), pruned-history (4444) and
 * other node errors.
 *
 * <p>Malformed or noncanonical results throw an unchecked {@link
 * tools.jackson.databind.exc.MismatchedInputException} during deserialization, including from
 * {@code Request.send()}. This is a local decoding failure, not a JSON-RPC error response: {@code
 * hasError()} cannot be inspected because no response is returned. Catch {@link
 * tools.jackson.core.JacksonException} separately from {@link java.io.IOException}.
 *
 * <p>Missing or null account-level lists are treated as empty. Storage keys and values accept
 * 0x-prefixed hex strings of 1 to 64 digits, including padded 32-byte forms. Scalar fields and
 * nonempty written-slot change lists remain required.
 */
public class EthGetBlockAccessList extends Response<BlockAccessList> {
    @Override
    @JsonDeserialize(using = ResponseDeserialiser.class)
    public void setResult(BlockAccessList result) {
        super.setResult(result);
    }

    public Optional<BlockAccessList> getBlockAccessList() {
        return Optional.ofNullable(getResult());
    }

    public static class ResponseDeserialiser extends ValueDeserializer<BlockAccessList> {
        @Override
        public BlockAccessList deserialize(JsonParser parser, DeserializationContext context) {
            JsonNode result = parser.readValueAsTree();
            if (result.isNull()) {
                return null;
            }
            try {
                return new BlockAccessList(array(result, ResponseDeserialiser::account));
            } catch (IllegalArgumentException exception) {
                return context.reportInputMismatch(
                        BlockAccessList.class,
                        "Invalid block access list: %s",
                        exception.getMessage());
            }
        }

        private static AccountChanges account(JsonNode node) {
            return new AccountChanges(
                    text(required(node, "address")),
                    array(node.get("storageChanges"), ResponseDeserialiser::slot),
                    array(node.get("storageReads"), ResponseDeserialiser::storageInteger),
                    array(
                            node.get("balanceChanges"),
                            change ->
                                    new BalanceChange(
                                            index(change),
                                            quantity(required(change, "value"), 256))),
                    array(
                            node.get("nonceChanges"),
                            change ->
                                    new NonceChange(
                                            index(change),
                                            quantity(required(change, "value"), 64))),
                    array(
                            node.get("codeChanges"),
                            change ->
                                    new CodeChange(index(change), text(required(change, "code")))));
        }

        private static SlotChanges slot(JsonNode node) {
            return new SlotChanges(
                    storageInteger(required(node, "key")),
                    array(
                            required(node, "changes"),
                            change ->
                                    new StorageChange(
                                            index(change),
                                            storageInteger(required(change, "value")))));
        }

        private static long index(JsonNode node) {
            return quantity(required(node, "index"), 32).longValueExact();
        }

        private static JsonNode required(JsonNode node, String field) {
            JsonNode value = node.get(field);
            if (!node.isObject() || value == null || value.isNull()) {
                throw new IllegalArgumentException("Missing required field: " + field);
            }
            return value;
        }

        private static String text(JsonNode node) {
            if (!node.isString()) {
                throw new IllegalArgumentException("Expected a hex string");
            }
            return node.asString();
        }

        private static BigInteger storageInteger(JsonNode node) {
            String value = text(node);
            if (!value.matches("0x[0-9a-fA-F]{1,64}")) {
                throw new IllegalArgumentException(
                        "Expected a uint256 hex string of 1 to 64 digits");
            }
            return new BigInteger(value.substring(2), 16);
        }

        private static BigInteger quantity(JsonNode node, int bits) {
            String value = text(node);
            if (!value.matches("0x(0|[1-9a-fA-F][0-9a-fA-F]*)") || value.length() > 2 + bits / 4) {
                throw new IllegalArgumentException(
                        "Expected an unsigned " + bits + "-bit hex quantity");
            }
            return new BigInteger(value.substring(2), 16);
        }

        private static <T> List<T> array(JsonNode node, Function<JsonNode, T> decode) {
            if (node == null || node.isNull()) {
                return List.of();
            }
            if (!node.isArray()) {
                throw new IllegalArgumentException("Expected an array");
            }
            List<T> values = new ArrayList<>();
            for (JsonNode entry : node) {
                values.add(decode.apply(entry));
            }
            return values;
        }
    }
}
