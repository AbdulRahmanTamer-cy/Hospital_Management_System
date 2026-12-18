package com.careflow.exception;

/**
 * Base class for exceptional failures in CareFlow.
 *
 * <p>Exceptions are only used for situations the user cannot fix by correcting a form, such as
 * a failing disk or an action the current role is not allowed to perform. Ordinary validation
 * problems are returned as {@link com.careflow.common.Result} failures instead.</p>
 */
public class CareFlowException extends RuntimeException {

    public CareFlowException(String message) {
        super(message);
    }

    public CareFlowException(String message, Throwable cause) {
        super(message, cause);
    }
}
