package com.fashion.commerceapimocks.exception;

/** A mock configured with something it cannot act on — an unknown scenario name, say. */
public class MockConfigurationException extends RuntimeException {
    public MockConfigurationException(String message) { super(message); }
}
