package org.hiero.enterprise.contract.api;

import org.hiero.enterprise.contract.model.ContractEventLog;

import java.time.Instant;
import java.util.List;

/**
 * Pull-based repository for querying historical smart contract event logs from the Hiero Mirror Node.
 *
 * <p>This interface complements {@link ContractEventObserver} (push-based, real-time delivery)
 * with an on-demand query model for historical data access — useful for catch-up processing,
 * audit trails, and one-off lookups.
 *
 * <h2>Proposed placement in hiero-enterprise-java</h2>
 * <pre>
 * org.hiero.base.mirrornode.ContractLogRepository   ← this interface
 * org.hiero.spring.implementation.ContractLogRepositoryImpl  ← Spring impl
 * org.hiero.microprofile.implementation.ContractLogRepositoryImpl  ← Quarkus impl
 * </pre>
 *
 * <p>Follows the existing repository pattern in hiero-enterprise-java:
 * {@code ContractRepository}, {@code TransactionRepository}, {@code NftRepository}, etc.
 *
 * <h2>Usage</h2>
 * <pre>{@code
 * // All-time Transfer events for a given contract
 * List<ContractEventLog> transfers = contractLogRepository
 *     .findByEventSignature("0.0.98765", EventTopicDecoder.TRANSFER_EVENT_TOPIC);
 *
 * // Events emitted in the last hour
 * List<ContractEventLog> recent = contractLogRepository
 *     .findSince("0.0.98765", Instant.now().minus(1, ChronoUnit.HOURS));
 * }</pre>
 */
public interface ContractLogRepository {

    /**
     * Returns all event logs ever emitted by the given contract, oldest first.
     *
     * @param contractId the Hiero contract ID in {@code shard.realm.num} format
     * @return all event logs ordered by timestamp ascending
     */
    List<ContractEventLog> findAll(String contractId);

    /**
     * Returns event logs emitted by the given contract strictly after {@code since}.
     *
     * <p>Useful for incremental polling: call this with the timestamp of the last
     * processed log to fetch only new events.
     *
     * @param contractId the Hiero contract ID in {@code shard.realm.num} format
     * @param since      exclusive lower bound on the log timestamp
     * @return matching logs ordered by timestamp ascending
     */
    List<ContractEventLog> findSince(String contractId, Instant since);

    /**
     * Returns event logs matching a specific Solidity event (by {@code topics[0]} hash).
     *
     * <p>Use {@link org.hiero.enterprise.contract.util.EventTopicDecoder#TRANSFER_EVENT_TOPIC}
     * and similar constants for common events.
     *
     * @param contractId           the Hiero contract ID in {@code shard.realm.num} format
     * @param eventSignatureHash   keccak256 of the Solidity event signature,
     *                             e.g. {@code "0xddf252ad..."}
     * @return matching logs ordered by timestamp ascending
     */
    List<ContractEventLog> findByEventSignature(String contractId, String eventSignatureHash);

    /**
     * Returns event logs matching a specific event, emitted after {@code since}.
     *
     * <p>Combines {@link #findSince} and {@link #findByEventSignature} for efficient
     * incremental fetching of a single event type.
     *
     * @param contractId           the Hiero contract ID in {@code shard.realm.num} format
     * @param eventSignatureHash   keccak256 of the Solidity event signature
     * @param since                exclusive lower bound on the log timestamp
     * @return matching logs ordered by timestamp ascending
     */
    List<ContractEventLog> findByEventSignatureSince(
            String contractId, String eventSignatureHash, Instant since);
}
