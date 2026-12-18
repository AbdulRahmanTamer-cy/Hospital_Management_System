package com.careflow.exception;

/** Data could not be read from or written to disk. */
public class StorageException extends CareFlowException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
