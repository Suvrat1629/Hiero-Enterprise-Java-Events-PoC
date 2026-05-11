package org.hiero.enterprise.contract.model;

import java.time.Instant;
import java.util.List;

/**
 * Immutable value object representing a smart contract event log from the Hiero network.
 *
 * <p>Maps directly to the structure returned by the Hiero Mirror Node
 * {@code /api/v1/contracts/{id}/results/logs} endpoint. Each log corresponds
 * to a Solidity {@code emit} statement executed during a contract call.
 *
 * <p>In Solidity, an event like:
 * <pre>{@code
 * event Transfer(address indexed from, address indexed to, uint256 value);
 * emit Transfer(sender, recipient, amount);
 * }</pre>
 * produces a log with:
 * <ul>
 *   <li>{@code topics[0]} = keccak256("Transfer(address,address,uint256)") — the event signature</li>
 *   <li>{@code topics[1..n]} = ABI-encoded indexed parameters</li>
 *   <li>{@code data} = ABI-encoded non-indexed parameters</li>
 * </ul>
 */
public final class ContractEventLog {

    private final String contractId;
    private final String transactionHash;
    private final int logIndex;
    private final List<String> topics;
    private final String data;
    private final Instant timestamp;
    private final long blockNumber;

    private ContractEventLog(Builder builder) {
        this.contractId = builder.contractId;
        this.transactionHash = builder.transactionHash;
        this.logIndex = builder.logIndex;
        this.topics = List.copyOf(builder.topics);
        this.data = builder.data;
        this.timestamp = builder.timestamp;
        this.blockNumber = builder.blockNumber;
    }

    /**
     * The Hiero contract ID (shard.realm.num) that emitted this log.
     */
    public String getContractId() { return contractId; }

    /**
     * The transaction hash of the contract call that produced this log.
     */
    public String getTransactionHash() { return transactionHash; }

    /**
     * The index of this log within its transaction (0-based).
     */
    public int getLogIndex() { return logIndex; }

    /**
     * ABI-encoded topics. {@code topics[0]} is always the event signature hash.
     * Subsequent topics are indexed event parameters.
     */
    public List<String> getTopics() { return topics; }

    /**
     * ABI-encoded non-indexed event parameters.
     */
    public String getData() { return data; }

    /**
     * The consensus timestamp of the transaction that emitted this log.
     */
    public Instant getTimestamp() { return timestamp; }

    public long getBlockNumber() { return blockNumber; }

    @Override
    public String toString() {
        return "ContractEventLog{contractId='" + contractId
                + "', txHash='" + transactionHash
                + "', logIndex=" + logIndex
                + ", topics=" + topics + "}";
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String contractId;
        private String transactionHash;
        private int logIndex;
        private List<String> topics = List.of();
        private String data = "0x";
        private Instant timestamp = Instant.now();
        private long blockNumber;

        public Builder contractId(String contractId) { this.contractId = contractId; return this; }
        public Builder transactionHash(String hash) { this.transactionHash = hash; return this; }
        public Builder logIndex(int index) { this.logIndex = index; return this; }
        public Builder topics(List<String> topics) { this.topics = topics; return this; }
        public Builder data(String data) { this.data = data; return this; }
        public Builder timestamp(Instant timestamp) { this.timestamp = timestamp; return this; }
        public Builder blockNumber(long blockNumber) { this.blockNumber = blockNumber; return this; }

        public ContractEventLog build() {
            if (contractId == null) throw new IllegalStateException("contractId is required");
            if (transactionHash == null) throw new IllegalStateException("transactionHash is required");
            return new ContractEventLog(this);
        }
    }
}
