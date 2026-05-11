package org.hiero.enterprise.contract.impl;

import org.hiero.enterprise.contract.model.ContractEventLog;

import java.time.Instant;
import java.util.List;

/**
 * Abstraction over the Hiero Mirror Node REST API for fetching contract logs.
 *
 * <p>In a full implementation this would use an HTTP client (e.g. Java 11+
 * {@code HttpClient}) to call:
 * <pre>
 * GET /api/v1/contracts/{contractId}/results/logs?timestamp=gt:{since}&order=asc&limit=100
 * </pre>
 *
 * <p>Keeping this as an interface makes the {@link MirrorNodeContractEventObserver}
 * fully testable without a live Mirror Node — swap in the {@link MockMirrorNodeClient}
 * for tests.
 */
public interface MirrorNodeClient {

    /**
     * Fetches contract event logs emitted after {@code since}.
     *
     * @param contractId the Hiero contract ID (shard.realm.num)
     * @param since      fetch logs with timestamp strictly after this instant
     * @return ordered list of matching logs, oldest first
     */
    List<ContractEventLog> fetchLogs(String contractId, Instant since);
}
