package org.hiero.enterprise.contract.impl;

/**
 * Thrown when the Hiero Mirror Node returns an error response or is unreachable.
 *
 * <p>In the full hiero-enterprise-java integration this would map to
 * {@code org.hiero.base.HieroException}.
 */
public final class MirrorNodeException extends RuntimeException {

    public MirrorNodeException(String message) {
        super(message);
    }

    public MirrorNodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
