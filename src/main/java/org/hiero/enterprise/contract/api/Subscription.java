package org.hiero.enterprise.contract.api;

/**
 * A handle to an active event log subscription.
 *
 * <p>Calling {@link #cancel()} stops delivery of events to the registered
 * callback and releases any resources held by the subscription. Safe to
 * call multiple times.
 */
public interface Subscription {

    /**
     * Cancels this subscription. No further events will be delivered
     * to the registered callback after this method returns.
     */
    void cancel();

    /**
     * Returns {@code true} if this subscription is still active.
     */
    boolean isActive();
}
