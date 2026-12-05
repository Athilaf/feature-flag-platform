package com.athilaf.flagplatform.client;

public class FlagTransportException extends Exception {
    public FlagTransportException(String message, Throwable cause) {
        super(message, cause);
    }

    public FlagTransportException(String message) {
        super(message);
    }
}
