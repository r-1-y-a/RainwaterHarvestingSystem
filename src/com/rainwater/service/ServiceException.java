package com.rainwater.service;

/**
 * Thrown when something cannot be done: invalid input, a broken business rule or a database
 * problem. The message is written for the user, so the UI can show it as it is.
 */
public class ServiceException extends Exception {

    public ServiceException(String message) {
        super(message);
    }

    public ServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
