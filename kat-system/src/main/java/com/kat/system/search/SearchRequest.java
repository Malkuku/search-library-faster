package com.kat.system.search;

import com.fasterxml.jackson.annotation.JsonAlias;

public record SearchRequest(String query, @JsonAlias("pageNum") Integer page, Integer pageSize) {
    int normalizedPage() {
        return page == null ? 1 : page;
    }

    int normalizedPageSize() {
        return pageSize == null ? 10 : pageSize;
    }
}
