package com.synapsesai.execution.simulator.exception;

/**
 * Thrown when a wallet withdrawal exceeds the available balance.
 */
public class InsufficientBalanceException extends RuntimeException {

    public InsufficientBalanceException(String message) {
        super(message);
    }
}
