package org.hiero.enterprise.contract;

import org.hiero.enterprise.contract.api.ContractLogRepository;
import org.hiero.enterprise.contract.impl.MirrorNodeClient;
import org.hiero.enterprise.contract.impl.MirrorNodeContractLogRepository;
import org.hiero.enterprise.contract.model.ContractEventLog;
import org.hiero.enterprise.contract.util.EventTopicDecoder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContractLogRepositoryTest {

    private static final String CONTRACT_ID = "0.0.98765";
    private static final String TRANSFER_TOPIC = EventTopicDecoder.TRANSFER_EVENT_TOPIC;
    private static final String APPROVAL_TOPIC = EventTopicDecoder.APPROVAL_EVENT_TOPIC;

    @Mock
    private MirrorNodeClient mirrorNodeClient;

    private ContractLogRepository repository;

    @BeforeEach
    void setUp() {
        repository = new MirrorNodeContractLogRepository(mirrorNodeClient);
    }

    @Test
    void findAll_returnsAllLogs() {
        List<ContractEventLog> expected = List.of(
                buildLog(TRANSFER_TOPIC, Instant.now().minusSeconds(60)),
                buildLog(APPROVAL_TOPIC, Instant.now().minusSeconds(30))
        );
        when(mirrorNodeClient.fetchLogs(eq(CONTRACT_ID), any())).thenReturn(expected);

        List<ContractEventLog> result = repository.findAll(CONTRACT_ID);

        assertEquals(2, result.size());
        verify(mirrorNodeClient).fetchLogs(eq(CONTRACT_ID), eq(Instant.ofEpochSecond(0)));
    }

    @Test
    void findSince_passesTimestampThroughToClient() {
        Instant since = Instant.now().minusSeconds(300);
        when(mirrorNodeClient.fetchLogs(CONTRACT_ID, since)).thenReturn(List.of());

        repository.findSince(CONTRACT_ID, since);

        verify(mirrorNodeClient).fetchLogs(CONTRACT_ID, since);
    }

    @Test
    void findByEventSignature_filtersToMatchingTopic() {
        List<ContractEventLog> mixed = List.of(
                buildLog(TRANSFER_TOPIC, Instant.now().minusSeconds(20)),
                buildLog(APPROVAL_TOPIC, Instant.now().minusSeconds(10))
        );
        when(mirrorNodeClient.fetchLogs(any(), any())).thenReturn(mixed);

        List<ContractEventLog> transfers = repository.findByEventSignature(CONTRACT_ID, TRANSFER_TOPIC);

        assertEquals(1, transfers.size());
        assertEquals(TRANSFER_TOPIC, transfers.get(0).getTopics().get(0));
    }

    @Test
    void findByEventSignature_noMatch_returnsEmptyList() {
        when(mirrorNodeClient.fetchLogs(any(), any())).thenReturn(List.of(
                buildLog(APPROVAL_TOPIC, Instant.now())
        ));

        List<ContractEventLog> result = repository.findByEventSignature(CONTRACT_ID, TRANSFER_TOPIC);

        assertTrue(result.isEmpty());
    }

    @Test
    void findByEventSignatureSince_combinesFilterAndTimestamp() {
        Instant since = Instant.now().minusSeconds(120);
        List<ContractEventLog> logsAfterSince = List.of(
                buildLog(TRANSFER_TOPIC, Instant.now().minusSeconds(60))
        );
        when(mirrorNodeClient.fetchLogs(CONTRACT_ID, since)).thenReturn(logsAfterSince);

        List<ContractEventLog> result =
                repository.findByEventSignatureSince(CONTRACT_ID, TRANSFER_TOPIC, since);

        assertEquals(1, result.size());
        verify(mirrorNodeClient).fetchLogs(CONTRACT_ID, since); // cursor is correct
    }

    @Test
    void findByEventSignatureSince_filtersOutNonMatchingTopics() {
        Instant since = Instant.now().minusSeconds(120);
        when(mirrorNodeClient.fetchLogs(CONTRACT_ID, since)).thenReturn(List.of(
                buildLog(APPROVAL_TOPIC, Instant.now().minusSeconds(60)) // different event
        ));

        List<ContractEventLog> result =
                repository.findByEventSignatureSince(CONTRACT_ID, TRANSFER_TOPIC, since);

        assertTrue(result.isEmpty());
    }

    private ContractEventLog buildLog(String topic0, Instant timestamp) {
        return ContractEventLog.builder()
                .contractId(CONTRACT_ID)
                .transactionHash("0xtx" + timestamp.toEpochMilli())
                .logIndex(0)
                .topics(List.of(topic0, "0xfrom000", "0xto00000"))
                .data("0x0000000000000000000000000000000000000000000000000de0b6b3a7640000")
                .timestamp(timestamp)
                .blockNumber(1000L)
                .build();
    }
}
