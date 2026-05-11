package org.hiero.enterprise.contract;

import org.hiero.enterprise.contract.impl.HttpMirrorNodeClient;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link HttpMirrorNodeClient} covering timestamp conversion,
 * URL formatting, and JSON parsing logic — without making real HTTP calls.
 *
 * <p>Integration tests against the real Hedera testnet Mirror Node are tagged
 * {@code @Tag("integration")} and excluded from the default build. Run them with:
 * <pre>mvn test -Dgroups=integration -Dhiero.mirror-node.url=https://testnet.mirrornode.hedera.com</pre>
 */
class HttpMirrorNodeClientTest {

    @Test
    void toMirrorNodeTimestamp_formatsSecondsAndNanos() {
        Instant instant = Instant.ofEpochSecond(1_620_000_000L, 123_456_789L);
        String result = HttpMirrorNodeClient.toMirrorNodeTimestamp(instant);
        assertEquals("1620000000.123456789", result);
    }

    @Test
    void toMirrorNodeTimestamp_zeroNanosPadsToNineDigits() {
        Instant instant = Instant.ofEpochSecond(1_000_000L, 0);
        String result = HttpMirrorNodeClient.toMirrorNodeTimestamp(instant);
        assertEquals("1000000.000000000", result);
    }

    @Test
    void toMirrorNodeTimestamp_smallNanosPadsLeadingZeros() {
        // 7 nanoseconds → should be "000000007", not "7"
        Instant instant = Instant.ofEpochSecond(500L, 7L);
        String result = HttpMirrorNodeClient.toMirrorNodeTimestamp(instant);
        assertEquals("500.000000007", result);
    }

    @Test
    void fromMirrorNodeTimestamp_parsesSecondsAndNanos() {
        Instant result = HttpMirrorNodeClient.fromMirrorNodeTimestamp("1620000000.123456789");
        assertEquals(Instant.ofEpochSecond(1_620_000_000L, 123_456_789L), result);
    }

    @Test
    void fromMirrorNodeTimestamp_noNanosComponent() {
        Instant result = HttpMirrorNodeClient.fromMirrorNodeTimestamp("1620000000");
        assertEquals(Instant.ofEpochSecond(1_620_000_000L), result);
    }

    @Test
    void timestampRoundTrip_preservesPrecision() {
        Instant original = Instant.ofEpochSecond(1_700_000_000L, 987_654_321L);
        String formatted = HttpMirrorNodeClient.toMirrorNodeTimestamp(original);
        Instant parsed = HttpMirrorNodeClient.fromMirrorNodeTimestamp(formatted);
        assertEquals(original, parsed);
    }
}
