package com.kat.system.search;

import com.kat.common.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class SearchExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(SearchExceptionHandler.class);

    @ExceptionHandler(SearchException.class)
    public ResponseEntity<Result<Void>> handle(SearchException exception) {
        HttpStatus status = switch (exception.errorCode()) {
            case INVALID_SEARCH_REQUEST -> HttpStatus.BAD_REQUEST;
            case OPENSEARCH_SEARCH_FAILED -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        log.error("Search request failed. errorCode={}, status={}", exception.errorCode().code(), status, exception);
        return ResponseEntity.status(status)
                .body(Result.error(status.value(), exception.errorCode().code() + ": " + exception.getMessage()));
    }
}
