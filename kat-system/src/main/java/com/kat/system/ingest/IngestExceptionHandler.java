package com.kat.system.ingest;

import com.kat.common.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class IngestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(IngestExceptionHandler.class);

    @ExceptionHandler(IngestException.class)
    public ResponseEntity<Result<Void>> handle(IngestException exception) {
        HttpStatus status = switch (exception.errorCode()) {
            case FILE_TOO_LARGE -> HttpStatus.PAYLOAD_TOO_LARGE;
            case INVALID_PDF, INVALID_DOCX, INVALID_RICH_TEXT, PDF_NO_TEXT, PDF_PARSE_FAILED,
                 DOCX_NO_TEXT, DOCX_PARSE_FAILED, RICH_TEXT_NO_TEXT, RICH_TEXT_PARSE_FAILED,
                 STORAGE_PATH_INVALID -> HttpStatus.BAD_REQUEST;
            case JOB_STATE_CONFLICT -> HttpStatus.CONFLICT;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        log.error("Ingest request failed. errorCode={}, status={}", exception.errorCode().code(), status, exception);
        return ResponseEntity.status(status)
                .body(Result.error(status.value(), exception.errorCode().code() + ": " + exception.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleOversizedMultipart(MaxUploadSizeExceededException exception) {
        log.warn("Multipart request exceeded the configured 50 MB source file limit", exception);
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Result.error(HttpStatus.PAYLOAD_TOO_LARGE.value(),
                        IngestErrorCode.FILE_TOO_LARGE.code() + ": Source file exceeds the 50 MB limit"));
    }
}
