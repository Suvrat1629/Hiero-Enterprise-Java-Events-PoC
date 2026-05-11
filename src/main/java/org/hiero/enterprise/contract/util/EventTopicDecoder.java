package org.hiero.enterprise.contract.util;

import java.math.BigInteger;
import java.util.List;

/**
 * Utilities for decoding ABI-encoded Solidity event topics and data fields.
 *
 * <h2>EVM Log Structure</h2>
 * When a Solidity contract executes {@code emit SomeEvent(arg1, arg2, ...)}, the EVM produces
 * a log entry with:
 * <ul>
 *   <li>{@code topics[0]} — keccak256 hash of the event signature, e.g.
 *       {@code keccak256("Transfer(address,address,uint256)")}. Always present.</li>
 *   <li>{@code topics[1..n]} — ABI-encoded <em>indexed</em> parameters, one 32-byte word each.</li>
 *   <li>{@code data} — ABI-encoded <em>non-indexed</em> parameters, packed sequentially,
 *       each occupying a 32-byte word.</li>
 * </ul>
 *
 * <h2>Decoding ERC-20 Transfer</h2>
 * <pre>{@code
 * // event Transfer(address indexed from, address indexed to, uint256 value)
 * ContractEventLog log = ...;
 * if (EventTopicDecoder.isEvent(log.getTopics(), EventTopicDecoder.TRANSFER_EVENT_TOPIC)) {
 *     String from   = EventTopicDecoder.decodeAddress(log.getTopics().get(1));
 *     String to     = EventTopicDecoder.decodeAddress(log.getTopics().get(2));
 *     BigInteger value = EventTopicDecoder.decodeUint256(log.getData(), 0);
 *     System.out.printf("Transfer: %s -> %s, amount=%s%n", from, to, value);
 * }
 * }</pre>
 */
public final class EventTopicDecoder {

    /** keccak256("Transfer(address,address,uint256)") — ERC-20 / ERC-721 Transfer */
    public static final String TRANSFER_EVENT_TOPIC =
            "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";

    /** keccak256("Approval(address,address,uint256)") — ERC-20 Approval */
    public static final String APPROVAL_EVENT_TOPIC =
            "0x8c5be1e5ebec7d5bd14f71427d1e84f3dd0314c0f7b2291e5b200ac8c7c3b925";

    /** keccak256("Mint(address,uint256)") — common custom Mint event */
    public static final String MINT_EVENT_TOPIC =
            "0x0f6798a560793a54c3bcfe86a93cde1e73087d944c0ea20544137d4121396885";

    private EventTopicDecoder() {}

    /**
     * Returns {@code true} if {@code topics[0]} matches the given event signature hash.
     *
     * @param topics             the log topics list
     * @param eventSignatureHash keccak256 of the Solidity event signature
     */
    public static boolean isEvent(List<String> topics, String eventSignatureHash) {
        return !topics.isEmpty() && eventSignatureHash.equalsIgnoreCase(topics.get(0));
    }

    /**
     * Decodes an EVM address from a 32-byte ABI-encoded topic or data word.
     *
     * <p>Addresses are right-aligned (left-padded with zeros) in 32-byte words.
     * This method strips the 12-byte padding and returns the 20-byte hex address
     * with a {@code 0x} prefix.
     *
     * @param paddedHex 32-byte hex string (with or without {@code 0x} prefix)
     * @return the decoded Ethereum address, e.g. {@code "0xabcdef..."}
     */
    public static String decodeAddress(String paddedHex) {
        String hex = stripPrefix(paddedHex);
        // Address occupies the last 40 hex chars (20 bytes) of the 64-char word
        return "0x" + (hex.length() > 40 ? hex.substring(hex.length() - 40) : hex);
    }

    /**
     * Decodes a uint256 from a 32-byte ABI-encoded topic.
     *
     * @param hexValue 32-byte hex string (with or without {@code 0x} prefix)
     * @return the decoded unsigned integer
     */
    public static BigInteger decodeUint256(String hexValue) {
        String hex = stripPrefix(hexValue);
        return hex.isEmpty() ? BigInteger.ZERO : new BigInteger(hex, 16);
    }

    /**
     * Decodes a uint256 from a specific 32-byte word inside a packed ABI {@code data} field.
     *
     * @param data      the full ABI-encoded data hex string (with or without {@code 0x} prefix)
     * @param wordIndex zero-based index of the 32-byte word to decode
     * @return the decoded unsigned integer
     * @throws IllegalArgumentException if the data is too short for the requested word
     */
    public static BigInteger decodeUint256FromData(String data, int wordIndex) {
        String hex = stripPrefix(data);
        int start = wordIndex * 64;
        if (start + 64 > hex.length()) {
            throw new IllegalArgumentException(
                    "ABI data (" + hex.length() / 2 + " bytes) too short to read word at index " + wordIndex);
        }
        return new BigInteger(hex.substring(start, start + 64), 16);
    }

    /**
     * Decodes a boolean from a 32-byte ABI-encoded topic or data word.
     *
     * @param hexValue 32-byte hex string
     * @return {@code true} if the value is non-zero
     */
    public static boolean decodeBoolean(String hexValue) {
        return !decodeUint256(hexValue).equals(BigInteger.ZERO);
    }

    /**
     * Returns the human-readable Solidity event signature for well-known ERC-20/ERC-721 events,
     * or the raw topic hash if unrecognised.
     *
     * @param topic0 the value of {@code topics[0]}
     * @return a human-readable event name, or the hex hash
     */
    public static String resolveEventName(String topic0) {
        return switch (topic0.toLowerCase()) {
            case "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef" ->
                    "Transfer(address,address,uint256)";
            case "0x8c5be1e5ebec7d5bd14f71427d1e84f3dd0314c0f7b2291e5b200ac8c7c3b925" ->
                    "Approval(address,address,uint256)";
            case "0x0f6798a560793a54c3bcfe86a93cde1e73087d944c0ea20544137d4121396885" ->
                    "Mint(address,uint256)";
            default -> topic0;
        };
    }

    private static String stripPrefix(String hex) {
        return (hex.startsWith("0x") || hex.startsWith("0X")) ? hex.substring(2) : hex;
    }
}
