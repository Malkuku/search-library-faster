package com.kat.system.search;

public record SearchRequest(String query, Integer page, Integer pageSize) {
    int normalizedPage() {
        return page == null ? 1 : page;
    }

    int normalizedPageSize() {
        return pageSize == null ? 10 : pageSize;
    }
}
