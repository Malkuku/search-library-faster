package com.kat.system.storage;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalPdfStorageTest {

    @TempDir
    Path root;

    @Test
    void storesRelativeKeyAndValidatesActualSize() throws Exception {
        StorageProperties properties = properties(root);
        LocalPdfStorage storage = new LocalPdfStorage(properties, 16);
        byte[] pdf = "%PDF-1234567890".getBytes();

        StoredPdf stored = storage.store(UUID.randomUUID(), UUID.randomUUID(), "sample.pdf",
                "application/pdf", pdf.length, new ByteArrayInputStream(pdf));

        assertThat(Path.of(stored.storageKey()).isAbsolute()).isFalse();
        assertThat(Files.readAllBytes(storage.resolve(stored.storageKey()))).isEqualTo(pdf);
        assertThat(stored.sha256()).hasSize(64);

        byte[] oversized = "%PDF-1234567890123456".getBytes();
        assertThatThrownBy(() -> storage.store(UUID.randomUUID(), UUID.randomUUID(), "sample.pdf",
                "application/pdf", 10, new ByteArrayInputStream(oversized)))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.FILE_TOO_LARGE));
    }

    @Test
    void rejectsMetadataAndPathEscape() {
        LocalPdfStorage storage = new LocalPdfStorage(properties(root));

        assertThatThrownBy(() -> storage.store(UUID.randomUUID(), UUID.randomUUID(), "sample.txt",
                "text/plain", 5, new ByteArrayInputStream("hello".getBytes())))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_PDF));
        assertThatThrownBy(() -> storage.resolve("../outside.pdf"))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.STORAGE_PATH_INVALID));
        assertThatThrownBy(() -> storage.store(UUID.randomUUID(), UUID.randomUUID(), "sample.pdf",
                "application/pdf", LocalPdfStorage.MAX_PDF_BYTES + 1,
                new ByteArrayInputStream("%PDF-".getBytes())))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.FILE_TOO_LARGE));
    }

    @Test
    void reportsReadDiagnosticWhenStoredFileCannotBeOpened() {
        LocalPdfStorage storage = new LocalPdfStorage(properties(root));

        assertThatThrownBy(() -> storage.open("documents/missing/source.docx"))
                .isInstanceOfSatisfying(IngestException.class, exception -> {
                    assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.STORAGE_READ_FAILED);
                    assertThat(exception.getMessage()).contains(
                            "storageKey=documents/missing/source.docx",
                            "resolvedPath=" + root.resolve("documents/missing/source.docx"),
                            "exists=false",
                            "regularFile=false",
                            "readable=false",
                            "exceptionType=java.nio.file.NoSuchFileException"
                    );
                });
    }

    private StorageProperties properties(Path path) {
        StorageProperties properties = new StorageProperties();
        properties.setRoot(path);
        return properties;
    }
}
