package com.kat.system.search;

public enum SearchErrorCode {
    INVALID_SEARCH_REQUEST("INVALID_SEARCH_REQUEST"),
    OPENSEARCH_SEARCH_FAILED("OPENSEARCH_SEARCH_FAILED");

    private final String code;

    SearchErrorCode(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
