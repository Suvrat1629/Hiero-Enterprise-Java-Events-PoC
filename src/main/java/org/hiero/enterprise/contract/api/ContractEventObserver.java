package org.hiero.enterprise.contract.api;

import org.hiero.enterprise.contract.model.ContractEventLog;

import java.util.function.Consumer;

/**
 * Public API for observing smart contract events and logs from the Hiero network.
 *
 * <p>This is the primary interface that enterprise Java applications interact with.
 * Implementations poll the Hiero Mirror Node's contract log endpoints and deliver
 * events to registered callbacks.
 *
 * <p>The API is designed to integrate naturally with enterprise Java frameworks:
 * <ul>
 *   <li>Spring Boot: register as a {@code @Bean} and inject where needed</li>
 *   <li>Quarkus: use as a CDI {@code @ApplicationScoped} bean</li>
 *   <li>JakartaEE: inject as an {@code @ApplicationScoped} CDI bean</li>
 * </ul>
 *
 * <p>Usage:
 * <pre>{@code
 * // Register a callback for all events from a contract
 * Subscription sub = observer.subscribe("0.0.98765", event -> {
 *     System.out.println("Event received: " + event.getTopics());
 * });
 *
 * // Register a callback for a specific event signature (e.g. Transfer events only)
 * String transferSignatureHash = "0xddf252ad..."; // keccak256("Transfer(address,address,uint256)")
 * Subscription sub = observer.subscribeToEvent("0.0.98765", transferSignatureHash, event -> {
 *     // handle Transfer event
 * });
 *
 * // Cancel the subscription when done
 * sub.cancel();
 * }</pre>
 */
public interface ContractEventObserver extends AutoCloseable {

    /**
     * Subscribes to ALL event logs emitted by the given contract.
     *
     * @param contractId the Hiero contract ID in shard.realm.num format
     * @param callback   invoked for each new event log
     * @return a {@link Subscription} that can be cancelled
     */
    Subscription subscribe(String contractId, Consumer<ContractEventLog> callback);

    /**
     * Subscribes to event logs matching a specific event signature hash.
     *
     * <p>The {@code eventSignatureHash} is {@code keccak256(eventSignature)}, e.g.
     * {@code keccak256("Transfer(address,address,uint256)")} for ERC-20 Transfer events.
     * This matches {@code topics[0]} of each log, which the EVM always sets to the
     * event signature hash.
     *
     * @param contractId           the Hiero contract ID in shard.realm.num format
     * @param eventSignatureHash   the keccak256 hash of the Solidity event signature
     * @param callback             invoked for each matching event log
     * @return a {@link Subscription} that can be cancelled
     */
    Subscription subscribeToEvent(String contractId, String eventSignatureHash, Consumer<ContractEventLog> callback);

    @Override
    void close();
}
