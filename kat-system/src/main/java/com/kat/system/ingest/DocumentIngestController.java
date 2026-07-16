package com.kat.system.ingest;

import com.kat.common.domain.Result;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping
public class DocumentIngestController {

    private final DocumentIngestService service;

    public DocumentIngestController(DocumentIngestService service) {
        this.service = service;
    }

    @PostMapping(path = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Result<InitialIngestResponse>> create(
            @RequestParam("title") String title,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Result.success(service.createInitial(title, file), "摄取任务已创建"));
    }

    @PostMapping(path = "/documents/rich-text", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Result<InitialIngestResponse>> createRichText(
            @RequestBody RichTextCreateRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Result.success(service.createInitialRichText(request), "摄取任务已创建"));
    }

    @GetMapping("/jobs/{jobId}")
    public Result<JobStatusResponse> job(@PathVariable UUID jobId) {
        return Result.success(service.getJob(jobId));
    }
}
