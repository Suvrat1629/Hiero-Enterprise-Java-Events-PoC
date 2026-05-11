package org.hiero.enterprise.contract.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.hiero.enterprise.contract.model.ContractEventLog;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Production implementation of {@link MirrorNodeClient} that calls the real
 * Hiero Mirror Node REST API using Java's built-in {@code HttpClient}.
 *
 * <p>Calls:
 * <pre>
 * GET /api/v1/contracts/{contractId}/results/logs?timestamp=gt:{since}&order=asc&limit=100
 * </pre>
 *
 * <p>Automatically follows Mirror Node pagination via the {@code links.next} field,
 * so callers always receive the complete set of new logs since the cursor.
 *
 * <p>Example (against Hedera testnet):
 * <pre>{@code
 * MirrorNodeClient client =
 *     new HttpMirrorNodeClient("https://testnet.mirrornode.hedera.com");
 * List<ContractEventLog> logs = client.fetchLogs("0.0.98765", Instant.now().minusSeconds(60));
 * }</pre>
 */
public final class HttpMirrorNodeClient implements MirrorNodeClient {

    private static final int PAGE_LIMIT = 100;

    private final String baseUrl;
    private final HttpClient httpClient;

    public HttpMirrorNodeClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public List<ContractEventLog> fetchLogs(String contractId, Instant since) {
        String timestamp = toMirrorNodeTimestamp(since);
        String initialUrl = baseUrl
                + "/api/v1/contracts/" + contractId + "/results/logs"
                + "?timestamp=gt:" + timestamp + "&order=asc&limit=" + PAGE_LIMIT;

        List<ContractEventLog> allLogs = new ArrayList<>();
        String nextUrl = initialUrl;

        while (nextUrl != null) {
            String responseBody = get(nextUrl);
            JsonObject json = JsonParser.parseString(responseBody).getAsJsonObject();

            JsonArray logsArray = json.getAsJsonArray("logs");
            for (JsonElement elem : logsArray) {
                allLogs.add(parseLog(elem.getAsJsonObject()));
            }

            // Follow pagination
            nextUrl = null;
            JsonObject links = json.getAsJsonObject("links");
            if (links != null) {
                JsonElement next = links.get("next");
                if (next != null && !next.isJsonNull()) {
                    nextUrl = baseUrl + next.getAsString();
                }
            }
        }

        return allLogs;
    }

    private String get(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new MirrorNodeException(
                        "Mirror Node returned HTTP " + response.statusCode()
                                + " for " + url + ": " + response.body());
            }
            return response.body();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new MirrorNodeException("Failed to reach Mirror Node at " + url, e);
        }
    }

    private static ContractEventLog parseLog(JsonObject log) {
        String contractId = log.has("contract_id") && !log.get("contract_id").isJsonNull()
                ? log.get("contract_id").getAsString() : "";
        String txHash = log.has("transaction_hash") && !log.get("transaction_hash").isJsonNull()
                ? log.get("transaction_hash").getAsString() : "";
        int index = log.has("index") ? log.get("index").getAsInt() : 0;
        String data = log.has("data") && !log.get("data").isJsonNull()
                ? log.get("data").getAsString() : "0x";
        long blockNumber = log.has("block_number") ? log.get("block_number").getAsLong() : 0L;
        String timestampStr = log.has("timestamp") ? log.get("timestamp").getAsString() : "0.0";
        Instant timestamp = fromMirrorNodeTimestamp(timestampStr);

        List<String> topics = new ArrayList<>();
        if (log.has("topics")) {
            for (JsonElement t : log.getAsJsonArray("topics")) {
                if (!t.isJsonNull()) topics.add(t.getAsString());
            }
        }

        return ContractEventLog.builder()
                .contractId(contractId)
                .transactionHash(txHash)
                .logIndex(index)
                .data(data)
                .blockNumber(blockNumber)
                .timestamp(timestamp)
                .topics(topics)
                .build();
    }

    /**
     * Converts an {@link Instant} to the Mirror Node timestamp query format {@code seconds.nanos}.
     * The Mirror Node requires exactly 9 decimal digits for the nanoseconds component.
     */
    public static String toMirrorNodeTimestamp(Instant instant) {
        return instant.getEpochSecond() + "." + String.format("%09d", instant.getNano());
    }

    /**
     * Parses a Mirror Node timestamp string ({@code "seconds.nanoseconds"}) into an {@link Instant}.
     */
    public static Instant fromMirrorNodeTimestamp(String timestamp) {
        int dotIndex = timestamp.indexOf('.');
        if (dotIndex < 0) {
            return Instant.ofEpochSecond(Long.parseLong(timestamp));
        }
        long seconds = Long.parseLong(timestamp.substring(0, dotIndex));
        long nanos = Long.parseLong(timestamp.substring(dotIndex + 1));
        return Instant.ofEpochSecond(seconds, nanos);
    }
}
