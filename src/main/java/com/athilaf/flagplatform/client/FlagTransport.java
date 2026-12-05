package com.athilaf.flagplatform.client;

/** Abstraction over "however we actually reach the flag service" -- lets tests inject a fake. */
public interface FlagTransport {
    boolean fetch(String flagKey, String tenantId, String userId) throws FlagTransportException;
}
