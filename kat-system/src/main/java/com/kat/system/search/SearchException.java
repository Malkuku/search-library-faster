package com.kat.system.search;

public class SearchException extends RuntimeException {

    private final SearchErrorCode errorCode;

    public SearchException(SearchErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public SearchException(SearchErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public SearchErrorCode errorCode() {
        return errorCode;
    }
}
