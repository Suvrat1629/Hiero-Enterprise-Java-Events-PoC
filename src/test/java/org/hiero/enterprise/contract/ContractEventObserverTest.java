package org.hiero.enterprise.contract;

import org.hiero.enterprise.contract.api.ContractEventObserver;
import org.hiero.enterprise.contract.api.Subscription;
import org.hiero.enterprise.contract.impl.MirrorNodeContractEventObserver;
import org.hiero.enterprise.contract.mock.MockMirrorNodeClient;
import org.hiero.enterprise.contract.model.ContractEventLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ContractEventObserverTest {

    // keccak256("Transfer(address,address,uint256)") — standard ERC-20
    private static final String TRANSFER_SIG_HASH =
            "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";

    private static final String APPROVAL_SIG_HASH =
            "0x8c5be1e5ebec7d5bd14f71427d1e84f3dd0314c0f7b2291e5b200ac8c7c3b925";

    private static final String CONTRACT_ID = "0.0.98765";

    private MockMirrorNodeClient mockClient;
    private ContractEventObserver observer;

    @BeforeEach
    void setUp() {
        mockClient = new MockMirrorNodeClient();
        observer = new MirrorNodeContractEventObserver(mockClient, 50); // 50ms poll for fast tests
    }

    @AfterEach
    void tearDown() {
        observer.close();
    }

    @Test
    void subscribe_allEvents_receivesAllLogs() throws InterruptedException {
        List<ContractEventLog> received = new CopyOnWriteArrayList<>();

        observer.subscribe(CONTRACT_ID, received::add);

        mockClient.addLog(makeTransferLog(Instant.now().plusMillis(10)));
        mockClient.addLog(makeApprovalLog(Instant.now().plusMillis(20)));

        // Give the poller time to pick up the events
        TimeUnit.MILLISECONDS.sleep(200);

        assertEquals(2, received.size());
    }

    @Test
    void subscribeToEvent_transferOnly_receivesOnlyTransferLogs() throws InterruptedException {
        List<ContractEventLog> received = new CopyOnWriteArrayList<>();

        observer.subscribeToEvent(CONTRACT_ID, TRANSFER_SIG_HASH, received::add);

        mockClient.addLog(makeTransferLog(Instant.now().plusMillis(10)));
        mockClient.addLog(makeApprovalLog(Instant.now().plusMillis(20)));

        TimeUnit.MILLISECONDS.sleep(200);

        assertEquals(1, received.size());
        assertEquals(TRANSFER_SIG_HASH, received.get(0).getTopics().get(0));
    }

    @Test
    void subscription_cancel_stopsDelivery() throws InterruptedException {
        List<ContractEventLog> received = new CopyOnWriteArrayList<>();
        Subscription sub = observer.subscribe(CONTRACT_ID, received::add);

        mockClient.addLog(makeTransferLog(Instant.now().plusMillis(10)));
        TimeUnit.MILLISECONDS.sleep(200);
        assertEquals(1, received.size());

        sub.cancel();
        assertFalse(sub.isActive());

        mockClient.addLog(makeTransferLog(Instant.now().plusMillis(10)));
        TimeUnit.MILLISECONDS.sleep(200);

        // Still 1 — no new event delivered after cancel
        assertEquals(1, received.size());
    }

    @Test
    void multipleSubscribers_sameContract_eachReceivesEvents() throws InterruptedException {
        List<ContractEventLog> receivedA = new CopyOnWriteArrayList<>();
        List<ContractEventLog> receivedB = new CopyOnWriteArrayList<>();

        observer.subscribe(CONTRACT_ID, receivedA::add);
        observer.subscribe(CONTRACT_ID, receivedB::add);

        mockClient.addLog(makeTransferLog(Instant.now().plusMillis(10)));
        TimeUnit.MILLISECONDS.sleep(200);

        assertEquals(1, receivedA.size());
        assertEquals(1, receivedB.size());
    }

    @Test
    void subscribe_invalidContractId_throwsIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () ->
                observer.subscribe("not-valid-id", log -> {}));
    }

    @Test
    void contractEventLog_builder_constructsCorrectly() {
        ContractEventLog log = ContractEventLog.builder()
                .contractId(CONTRACT_ID)
                .transactionHash("0xabc123")
                .logIndex(0)
                .topics(List.of(TRANSFER_SIG_HASH, "0xfrom", "0xto"))
                .data("0x0000000000000000000000000000000000000000000000000de0b6b3a7640000")
                .timestamp(Instant.now())
                .blockNumber(1001L)
                .build();

        assertEquals(CONTRACT_ID, log.getContractId());
        assertEquals(3, log.getTopics().size());
        assertEquals(TRANSFER_SIG_HASH, log.getTopics().get(0));
        assertEquals(1001L, log.getBlockNumber());
    }

    // --- Helpers ---

    private ContractEventLog makeTransferLog(Instant timestamp) {
        return ContractEventLog.builder()
                .contractId(CONTRACT_ID)
                .transactionHash("0xtransfer" + timestamp.toEpochMilli())
                .logIndex(0)
                .topics(List.of(TRANSFER_SIG_HASH, "0xfrom", "0xto"))
                .data("0x0000000000000000000000000000000000000000000000000de0b6b3a7640000")
                .timestamp(timestamp)
                .blockNumber(1000L)
                .build();
    }

    private ContractEventLog makeApprovalLog(Instant timestamp) {
        return ContractEventLog.builder()
                .contractId(CONTRACT_ID)
                .transactionHash("0xapproval" + timestamp.toEpochMilli())
                .logIndex(1)
                .topics(List.of(APPROVAL_SIG_HASH, "0xowner", "0xspender"))
                .data("0xffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff")
                .timestamp(timestamp)
                .blockNumber(1001L)
                .build();
    }
}
