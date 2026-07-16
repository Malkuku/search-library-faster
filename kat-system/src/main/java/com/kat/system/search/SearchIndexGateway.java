package com.kat.system.search;

import java.util.List;

public interface SearchIndexGateway {
    List<SearchIndexHit> search(String query, int candidateLimit);
}
