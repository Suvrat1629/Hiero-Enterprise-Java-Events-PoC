package org.hiero.enterprise.contract.mock;

import org.hiero.enterprise.contract.impl.MirrorNodeClient;
import org.hiero.enterprise.contract.model.ContractEventLog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory mock implementation of {@link MirrorNodeClient} for testing.
 *
 * <p>Allows tests to inject specific contract events and verify that
 * {@link org.hiero.enterprise.contract.impl.MirrorNodeContractEventObserver}
 * correctly filters, dispatches, and manages subscriptions — all without
 * a live Hiero Mirror Node.
 *
 * <p>Usage:
 * <pre>{@code
 * MockMirrorNodeClient mockClient = new MockMirrorNodeClient();
 *
 * // Inject a Transfer event
 * mockClient.addLog(ContractEventLog.builder()
 *         .contractId("0.0.98765")
 *         .transactionHash("0xabc123")
 *         .topics(List.of(TRANSFER_SIG_HASH, from, to))
 *         .data(amount)
 *         .timestamp(Instant.now())
 *         .build());
 * }</pre>
 */
public final class MockMirrorNodeClient implements MirrorNodeClient {

    private final List<ContractEventLog> logs = new CopyOnWriteArrayList<>();

    /**
     * Adds a log that will be returned by subsequent {@link #fetchLogs} calls.
     */
    public void addLog(ContractEventLog log) {
        logs.add(log);
    }

    /**
     * Clears all injected logs.
     */
    public void clear() {
        logs.clear();
    }

    @Override
    public List<ContractEventLog> fetchLogs(String contractId, Instant since) {
        List<ContractEventLog> result = new ArrayList<>();
        for (ContractEventLog log : logs) {
            if (log.getContractId().equals(contractId)
                    && log.getTimestamp().isAfter(since)) {
                result.add(log);
            }
        }
        return result;
    }
}
