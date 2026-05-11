package org.hiero.enterprise.contract;

import org.hiero.enterprise.contract.util.EventTopicDecoder;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventTopicDecoderTest {

    // 32-byte ABI-encoded address (left-padded with zeros)
    private static final String ADDRESS_PADDED =
            "0x000000000000000000000000a94f5374fce5edbc8e2a8697c15331677e6ebf0b";
    private static final String ADDRESS_EXPECTED = "0xa94f5374fce5edbc8e2a8697c15331677e6ebf0b";

    // 32-byte ABI-encoded uint256: 1,000,000,000,000,000,000 (1e18 = 1 token with 18 decimals)
    private static final String ONE_TOKEN_HEX =
            "0x0000000000000000000000000000000000000000000000000de0b6b3a7640000";
    private static final BigInteger ONE_TOKEN = new BigInteger("1000000000000000000");

    @Test
    void decodeAddress_stripsLeftPadding() {
        assertEquals(ADDRESS_EXPECTED, EventTopicDecoder.decodeAddress(ADDRESS_PADDED));
    }

    @Test
    void decodeAddress_withoutHexPrefix_works() {
        String noPrefixPadded = ADDRESS_PADDED.substring(2); // strip "0x"
        assertEquals(ADDRESS_EXPECTED, EventTopicDecoder.decodeAddress(noPrefixPadded));
    }

    @Test
    void decodeUint256_decodesOneToken() {
        BigInteger result = EventTopicDecoder.decodeUint256(ONE_TOKEN_HEX);
        assertEquals(ONE_TOKEN, result);
    }

    @Test
    void decodeUint256FromData_firstWord() {
        // data = two packed uint256 words: 1e18 followed by 500
        String twoWordData = ONE_TOKEN_HEX.substring(2)
                + "00000000000000000000000000000000000000000000000000000000000001f4";
        BigInteger firstWord = EventTopicDecoder.decodeUint256FromData(twoWordData, 0);
        BigInteger secondWord = EventTopicDecoder.decodeUint256FromData(twoWordData, 1);
        assertEquals(ONE_TOKEN, firstWord);
        assertEquals(BigInteger.valueOf(500), secondWord);
    }

    @Test
    void decodeUint256FromData_throwsIfTooShort() {
        assertThrows(IllegalArgumentException.class, () ->
                EventTopicDecoder.decodeUint256FromData(ONE_TOKEN_HEX, 1));
    }

    @Test
    void decodeBoolean_nonZeroIsTrue() {
        assertTrue(EventTopicDecoder.decodeBoolean("0x0000000000000000000000000000000000000000000000000000000000000001"));
    }

    @Test
    void decodeBoolean_zeroIsFalse() {
        assertFalse(EventTopicDecoder.decodeBoolean("0x0000000000000000000000000000000000000000000000000000000000000000"));
    }

    @Test
    void isEvent_matchesTransferSignature() {
        List<String> topics = List.of(EventTopicDecoder.TRANSFER_EVENT_TOPIC, ADDRESS_PADDED, ADDRESS_PADDED);
        assertTrue(EventTopicDecoder.isEvent(topics, EventTopicDecoder.TRANSFER_EVENT_TOPIC));
        assertFalse(EventTopicDecoder.isEvent(topics, EventTopicDecoder.APPROVAL_EVENT_TOPIC));
    }

    @Test
    void isEvent_emptyTopicsReturnsFalse() {
        assertFalse(EventTopicDecoder.isEvent(List.of(), EventTopicDecoder.TRANSFER_EVENT_TOPIC));
    }

    @Test
    void resolveEventName_knownTransfer() {
        assertEquals(
                "Transfer(address,address,uint256)",
                EventTopicDecoder.resolveEventName(EventTopicDecoder.TRANSFER_EVENT_TOPIC));
    }

    @Test
    void resolveEventName_unknownReturnsRawHash() {
        String unknown = "0xdeadbeef00000000000000000000000000000000000000000000000000000000";
        assertEquals(unknown, EventTopicDecoder.resolveEventName(unknown));
    }
}
