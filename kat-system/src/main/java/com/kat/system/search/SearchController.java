package com.kat.system.search;

import com.kat.common.domain.Result;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SearchController {

    private final SearchService service;

    public SearchController(SearchService service) {
        this.service = service;
    }

    @PostMapping("/search")
    public Result<SearchResponse> search(@RequestBody SearchRequest request) {
        return Result.success(service.search(request));
    }
}
