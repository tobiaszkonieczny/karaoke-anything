package com.karaokeanything.backend.processing;

/**
 * @param retryable true when the problem is likely temporary (separator down, server error),
 *                  false when the input itself was rejected (bad link, too long, not audio)
 */
public class SeparationException extends RuntimeException {

	private final boolean retryable;

	public SeparationException(String message, boolean retryable) {
		super(message);
		this.retryable = retryable;
	}

	public boolean isRetryable() {
		return retryable;
	}
}
