package org.hiero.enterprise.contract.impl;

import org.hiero.enterprise.contract.api.ContractLogRepository;
import org.hiero.enterprise.contract.model.ContractEventLog;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mirror Node-backed implementation of {@link ContractLogRepository}.
 *
 * <p>Delegates to {@link MirrorNodeClient} for HTTP-level log retrieval
 * and applies in-process filtering for topic-based queries. The Mirror Node
 * REST API supports timestamp cursors natively; topic filtering is applied
 * after retrieval (topic-indexed queries via URL params will be added once
 * the Mirror Node exposes that capability).
 */
public final class MirrorNodeContractLogRepository implements ContractLogRepository {

    private static final Instant EPOCH = Instant.ofEpochSecond(0);

    private final MirrorNodeClient mirrorNodeClient;

    public MirrorNodeContractLogRepository(MirrorNodeClient mirrorNodeClient) {
        this.mirrorNodeClient = mirrorNodeClient;
    }

    @Override
    public List<ContractEventLog> findAll(String contractId) {
        return mirrorNodeClient.fetchLogs(contractId, EPOCH);
    }

    @Override
    public List<ContractEventLog> findSince(String contractId, Instant since) {
        return mirrorNodeClient.fetchLogs(contractId, since);
    }

    @Override
    public List<ContractEventLog> findByEventSignature(String contractId, String eventSignatureHash) {
        return mirrorNodeClient.fetchLogs(contractId, EPOCH).stream()
                .filter(log -> !log.getTopics().isEmpty()
                        && eventSignatureHash.equalsIgnoreCase(log.getTopics().get(0)))
                .collect(Collectors.toList());
    }

    @Override
    public List<ContractEventLog> findByEventSignatureSince(
            String contractId, String eventSignatureHash, Instant since) {
        return mirrorNodeClient.fetchLogs(contractId, since).stream()
                .filter(log -> !log.getTopics().isEmpty()
                        && eventSignatureHash.equalsIgnoreCase(log.getTopics().get(0)))
                .collect(Collectors.toList());
    }
}
