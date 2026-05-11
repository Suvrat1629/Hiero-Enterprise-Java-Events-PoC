package org.hiero.enterprise.contract.spring;

import org.hiero.enterprise.contract.api.ContractEventObserver;
import org.hiero.enterprise.contract.api.ContractLogRepository;
import org.hiero.enterprise.contract.impl.HttpMirrorNodeClient;
import org.hiero.enterprise.contract.impl.MirrorNodeClient;
import org.hiero.enterprise.contract.impl.MirrorNodeContractEventObserver;
import org.hiero.enterprise.contract.impl.MirrorNodeContractLogRepository;

/**
 * Spring Boot auto-configuration for Hiero smart contract event observation.
 *
 * <h2>Proposed placement in hiero-enterprise-java</h2>
 * <pre>
 * hiero-enterprise-spring/src/main/java/org/hiero/spring/HieroEventAutoConfiguration.java
 * </pre>
 * referenced from {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 *
 * <h2>Usage</h2>
 * Add to {@code application.properties}:
 * <pre>
 * hiero.mirror-node.url=https://testnet.mirrornode.hedera.com
 * hiero.events.poll-interval-ms=2000
 * </pre>
 *
 * Then inject the beans:
 * <pre>{@code
 * @Service
 * public class TokenService {
 *
 *     public TokenService(ContractEventObserver observer) {
 *         observer.subscribeToEvent(
 *             "0.0.98765",
 *             EventTopicDecoder.TRANSFER_EVENT_TOPIC,
 *             this::handleTransfer
 *         );
 *     }
 *
 *     private void handleTransfer(ContractEventLog event) {
 *         String from  = EventTopicDecoder.decodeAddress(event.getTopics().get(1));
 *         String to    = EventTopicDecoder.decodeAddress(event.getTopics().get(2));
 *         BigInteger value = EventTopicDecoder.decodeUint256(event.getData(), 0);
 *         // ... process transfer
 *     }
 * }
 * }</pre>
 *
 * <p>Note: This class is intentionally free of Spring annotations so the PoC
 * compiles without a Spring Boot dependency. In the real hiero-enterprise-spring
 * module the annotations would be:
 * <ul>
 *   <li>{@code @AutoConfiguration} on the class</li>
 *   <li>{@code @Bean @ConditionalOnMissingBean} on each factory method</li>
 *   <li>{@code @Value("${hiero.mirror-node.url:...}")} on parameters</li>
 * </ul>
 */
public class HieroEventAutoConfiguration {

    private final String mirrorNodeUrl;
    private final long pollIntervalMs;

    /**
     * @param mirrorNodeUrl  Mirror Node base URL, e.g. {@code https://testnet.mirrornode.hedera.com}
     * @param pollIntervalMs how often to poll for new logs, in milliseconds
     */
    public HieroEventAutoConfiguration(String mirrorNodeUrl, long pollIntervalMs) {
        this.mirrorNodeUrl = mirrorNodeUrl;
        this.pollIntervalMs = pollIntervalMs;
    }

    // @Bean @ConditionalOnMissingBean
    public MirrorNodeClient mirrorNodeClient() {
        return new HttpMirrorNodeClient(mirrorNodeUrl);
    }

    // @Bean @ConditionalOnMissingBean
    public ContractEventObserver contractEventObserver() {
        return new MirrorNodeContractEventObserver(mirrorNodeClient(), pollIntervalMs);
    }

    // @Bean @ConditionalOnMissingBean
    public ContractLogRepository contractLogRepository() {
        return new MirrorNodeContractLogRepository(mirrorNodeClient());
    }
}
