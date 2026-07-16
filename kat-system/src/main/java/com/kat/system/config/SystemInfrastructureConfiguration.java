package com.kat.system.config;

import com.kat.system.document.chunk.DocumentChunker;
import com.kat.system.document.docx.DocxBlockParser;
import com.kat.system.document.pdf.PdfPageParser;
import com.kat.system.document.richtext.HtmlBlockParser;
import com.kat.system.document.richtext.MarkdownBlockParser;
import com.kat.system.storage.LocalPdfStorage;
import com.kat.system.storage.StorageProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({StorageProperties.class, OpenSearchProperties.class, WorkerProperties.class})
public class SystemInfrastructureConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SystemInfrastructureConfiguration.class);

    @Bean
    LocalPdfStorage localPdfStorage(StorageProperties properties) {
        return new LocalPdfStorage(properties);
    }

    @Bean
    PdfPageParser pdfPageParser() {
        return new PdfPageParser();
    }

    @Bean
    DocxBlockParser docxBlockParser() {
        return new DocxBlockParser();
    }

    @Bean
    HtmlBlockParser htmlBlockParser() {
        return new HtmlBlockParser();
    }

    @Bean
    MarkdownBlockParser markdownBlockParser() {
        return new MarkdownBlockParser();
    }

    @Bean
    DocumentChunker documentChunker() {
        return new DocumentChunker();
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.ingest.worker", name = "enabled", havingValue = "false")
    ApplicationRunner disabledIngestWorkerReporter() {
        return arguments -> log.info("Document ingest worker is disabled by app.ingest.worker.enabled=false");
    }
}
