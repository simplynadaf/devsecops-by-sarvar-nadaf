package com.sarvarnadaf.devsecops.api;

/** A requested part or tool does not exist. Mapped to HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String kind, String id) {
        super("No " + kind + " named '" + id + "'");
    }
}
