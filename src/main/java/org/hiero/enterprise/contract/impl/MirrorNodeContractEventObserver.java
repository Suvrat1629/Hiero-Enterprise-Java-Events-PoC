package org.hiero.enterprise.contract.impl;

import org.hiero.enterprise.contract.api.ContractEventObserver;
import org.hiero.enterprise.contract.api.Subscription;
import org.hiero.enterprise.contract.model.ContractEventLog;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Mirror Node-backed implementation of {@link ContractEventObserver}.
 *
 * <p>Polls the Hiero Mirror Node REST API endpoint:
 * {@code GET /api/v1/contracts/{contractId}/results/logs?timestamp=gt:{lastSeen}}
 *
 * <p>The polling interval is configurable. In a production implementation this
 * would be replaced by a WebSocket or gRPC stream subscription when the Mirror
 * Node supports it natively.
 *
 * <p>This class is thread-safe. Multiple subscriptions to the same contract
 * are coalesced into a single polling task to minimise Mirror Node API calls.
 */
public final class MirrorNodeContractEventObserver implements ContractEventObserver {

    private final MirrorNodeClient mirrorNodeClient;
    private final long pollIntervalMs;
    private final ScheduledExecutorService scheduler;

    // contractId -> list of active subscription handlers
    private final Map<String, List<SubscriptionHandler>> subscriptions = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> pollingTasks = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastSeenTimestamp = new ConcurrentHashMap<>();

    public MirrorNodeContractEventObserver(MirrorNodeClient mirrorNodeClient, long pollIntervalMs) {
        this.mirrorNodeClient = mirrorNodeClient;
        this.pollIntervalMs = pollIntervalMs;
        this.scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "hiero-event-poller");
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public Subscription subscribe(String contractId, Consumer<ContractEventLog> callback) {
        return registerHandler(contractId, null, callback);
    }

    @Override
    public Subscription subscribeToEvent(String contractId, String eventSignatureHash,
                                          Consumer<ContractEventLog> callback) {
        return registerHandler(contractId, eventSignatureHash, callback);
    }

    private Subscription registerHandler(String contractId, String eventSignatureHash,
                                          Consumer<ContractEventLog> callback) {
        validateContractId(contractId);

        SubscriptionHandler handler = new SubscriptionHandler(contractId, eventSignatureHash, callback);

        subscriptions.computeIfAbsent(contractId, k -> new CopyOnWriteArrayList<>()).add(handler);
        lastSeenTimestamp.putIfAbsent(contractId, Instant.now());

        // Start a polling task for this contract if one isn't already running
        pollingTasks.computeIfAbsent(contractId, id ->
                scheduler.scheduleAtFixedRate(
                        () -> pollAndDispatch(id),
                        0,
                        pollIntervalMs,
                        TimeUnit.MILLISECONDS));

        return handler;
    }

    private void pollAndDispatch(String contractId) {
        try {
            List<SubscriptionHandler> handlers = subscriptions.get(contractId);
            if (handlers == null || handlers.isEmpty()) {
                // All subscriptions for this contract were cancelled — stop polling
                ScheduledFuture<?> task = pollingTasks.remove(contractId);
                if (task != null) task.cancel(false);
                return;
            }

            Instant since = lastSeenTimestamp.getOrDefault(contractId, Instant.now());
            List<ContractEventLog> logs = mirrorNodeClient.fetchLogs(contractId, since);

            if (!logs.isEmpty()) {
                // Advance cursor to just after the latest received log to avoid re-delivery
                logs.stream()
                        .map(ContractEventLog::getTimestamp)
                        .max(Instant::compareTo)
                        .ifPresent(latest -> lastSeenTimestamp.put(contractId, latest.plusNanos(1)));

                for (ContractEventLog log : logs) {
                    for (SubscriptionHandler handler : handlers) {
                        if (handler.isActive() && handler.matches(log)) {
                            handler.deliver(log);
                        }
                    }
                }
            }

            // Remove cancelled handlers so they do not accumulate
            handlers.removeIf(h -> !h.isActive());

        } catch (Exception e) {
            // In production: route to a configurable error handler / dead-letter queue
            System.err.println("[hiero-event-poller] Error polling contract "
                    + contractId + ": " + e.getMessage());
        }
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
        pollingTasks.clear();
        subscriptions.clear();
    }

    private static void validateContractId(String contractId) {
        if (contractId == null || !contractId.matches("\\d+\\.\\d+\\.\\d+")) {
            throw new IllegalArgumentException("Invalid contract ID: " + contractId);
        }
    }

    /**
     * Internal subscription handle, also implements {@link Subscription}.
     */
    private static final class SubscriptionHandler implements Subscription {

        private final String contractId;
        private final String eventSignatureHash; // null = match all events
        private final Consumer<ContractEventLog> callback;
        private final AtomicBoolean active = new AtomicBoolean(true);

        SubscriptionHandler(String contractId, String eventSignatureHash, Consumer<ContractEventLog> callback) {
            this.contractId = contractId;
            this.eventSignatureHash = eventSignatureHash;
            this.callback = callback;
        }

        boolean matches(ContractEventLog log) {
            if (eventSignatureHash == null) return true;
            List<String> topics = log.getTopics();
            return !topics.isEmpty() && eventSignatureHash.equals(topics.get(0));
        }

        void deliver(ContractEventLog log) {
            try {
                callback.accept(log);
            } catch (Exception e) {
                System.err.println("[hiero-event-poller] Callback error for contract "
                        + contractId + ": " + e.getMessage());
            }
        }

        @Override
        public void cancel() {
            active.set(false);
        }

        @Override
        public boolean isActive() {
            return active.get();
        }
    }
}
