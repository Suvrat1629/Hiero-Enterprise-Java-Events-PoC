# Hiero Enterprise Java — Smart Contract Events PoC

A proof-of-concept for the proposed smart contract event and log observation API in [hiero-enterprise-java](https://github.com/hiero-ledger/hiero-enterprise-java).

Created as part of an application for the [LFDT Mentorship — Extending Hiero Enterprise Java with Smart Contract Event and Log APIs](https://github.com/LF-Decentralized-Trust-Mentorships/mentorship-program/issues/70).

## The Problem This Solves

Smart contract events are the primary mechanism for contracts to communicate with the outside world. In Solidity:

```solidity
event Transfer(address indexed from, address indexed to, uint256 value);
emit Transfer(sender, recipient, amount);
```

Accessing these events through the Hiero Mirror Node currently requires:
1. Knowing the correct REST endpoint (`/api/v1/contracts/{id}/results/logs`)
2. Implementing polling with timestamp cursors to avoid re-processing
3. Parsing ABI-encoded topics and data manually
4. Managing subscription lifecycle and cleanup

No clean abstraction exists in `hiero-enterprise-java` today. This PoC proposes one.

## The Proposed API

```java
// Subscribe to ALL events from a contract
Subscription sub = observer.subscribe("0.0.98765", event -> {
    System.out.println("New event: " + event.getTopics());
    System.out.println("Data: " + event.getData());
});

// Subscribe to SPECIFIC events (e.g. ERC-20 Transfer only)
String transferHash = "0xddf252ad..."; // keccak256("Transfer(address,address,uint256)")
Subscription sub = observer.subscribeToEvent("0.0.98765", transferHash, event -> {
    // Only Transfer events reach this callback
});

// Cancel when done
sub.cancel();
```

## Architecture

```
api/
├── ContractEventObserver.java   # Public interface — what enterprise apps use
└── Subscription.java            # Handle for cancelling subscriptions

impl/
├── MirrorNodeContractEventObserver.java  # Production impl — polls Mirror Node REST API
└── MirrorNodeClient.java                 # Abstraction over Mirror Node HTTP calls

mock/
└── MockMirrorNodeClient.java    # In-memory test double for fast, offline testing

model/
└── ContractEventLog.java        # Typed value object for a single event log
```

## Key Design Decisions

**Callback-based delivery** — matches the enterprise Java idiom (listeners, handlers) and integrates cleanly with Spring's `@EventListener` and CDI's `@Observes`.

**Interface + implementation separation** — `ContractEventObserver` is an interface, making it injectable and mockable in Spring/Quarkus/JakartaEE applications.

**Polling with timestamp cursors** — the Mirror Node REST API is polled on a configurable interval; the cursor advances to just after the last-seen log timestamp to avoid duplicates. This is replaceable with a WebSocket/streaming approach when the Mirror Node supports it natively.

**Testable without a live network** — `MockMirrorNodeClient` makes the poller fully testable offline by injecting logs directly.

**Subscription coalescing** — multiple subscriptions to the same contract share one polling task, minimising Mirror Node API load.

## Running the Tests

```bash
mvn test
```

All tests run entirely in-memory using `MockMirrorNodeClient` — no Hiero testnet account or Mirror Node connection required.

## Integration with Enterprise Frameworks

**Spring Boot:**
```java
@Configuration
public class HieroConfig {
    @Bean
    public ContractEventObserver contractEventObserver() {
        MirrorNodeClient client = new HttpMirrorNodeClient("https://testnet.mirrornode.hedera.com");
        return new MirrorNodeContractEventObserver(client, 2000); // 2s poll
    }
}

@Service
public class TokenTransferListener {
    @Autowired
    public TokenTransferListener(ContractEventObserver observer) {
        observer.subscribeToEvent("0.0.98765", TRANSFER_SIG_HASH, this::onTransfer);
    }

    private void onTransfer(ContractEventLog event) { /* ... */ }
}
```

## Next Steps (Full Implementation)

- Replace `MirrorNodeClient` stub with a real `HttpClient`-based implementation
- Add ABI decoding utilities to parse `topics` and `data` into typed Java values
- Add error handling, retry, and backoff for Mirror Node HTTP failures
- Add Spring Boot autoconfiguration (`@ConditionalOnProperty`, `application.properties` support)
- Add Quarkus CDI integration
- Add integration tests against Hiero testnet using Solo
