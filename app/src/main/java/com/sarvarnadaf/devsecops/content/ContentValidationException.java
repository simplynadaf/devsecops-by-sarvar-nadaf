package com.sarvarnadaf.devsecops.content;

/** Thrown at start-up when the content files are inconsistent, so a bad release never boots. */
public class ContentValidationException extends RuntimeException {

    public ContentValidationException(String message) {
        super(message);
    }
}
