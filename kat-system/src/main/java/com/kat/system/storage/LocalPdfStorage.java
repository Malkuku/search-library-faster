package com.kat.system.storage;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class LocalPdfStorage {

    public static final long MAX_PDF_BYTES = 50L * 1024 * 1024;

    private final Path root;
    private final long maxPdfBytes;

    public LocalPdfStorage(StorageProperties properties) {
        this(properties, MAX_PDF_BYTES);
    }

    LocalPdfStorage(StorageProperties properties, long maxPdfBytes) {
        this.root = Objects.requireNonNull(properties.getRoot(), "app.storage.root must not be null")
                .toAbsolutePath()
                .normalize();
        this.maxPdfBytes = maxPdfBytes;
    }

    public StoredPdf store(UUID documentId, UUID versionId, String originalFilename,
                           String contentType, long declaredSize, InputStream input) {
        validateMetadata(originalFilename, contentType, declaredSize);
        String storageKey = "documents/" + documentId + "/versions/" + versionId + "/source.pdf";
        Path target = resolve(storageKey);
        Path temporary = target.resolveSibling(target.getFileName() + ".part-" + UUID.randomUUID());
        try {
            Files.createDirectories(target.getParent());
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long byteSize;
            try (InputStream buffered = new BufferedInputStream(input);
                 OutputStream output = Files.newOutputStream(temporary)) {
                byteSize = copyValidatedPdf(buffered, output, digest);
            }
            moveAtomically(temporary, target);
            return new StoredPdf(storageKey, HexFormat.of().formatHex(digest.digest()), byteSize);
        } catch (IngestException exception) {
            deleteTemporary(temporary, exception);
            throw exception;
        } catch (IOException | NoSuchAlgorithmException exception) {
            IngestException failure = new IngestException(
                    IngestErrorCode.STORAGE_WRITE_FAILED,
                    "Failed to store PDF at key " + storageKey,
                    exception
            );
            deleteTemporary(temporary, failure);
            throw failure;
        }
    }

    public InputStream open(String storageKey) {
        Path path = resolve(storageKey);
        try {
            return Files.newInputStream(path);
        } catch (IOException exception) {
            throw new IngestException(
                    IngestErrorCode.STORAGE_READ_FAILED,
                    "Failed to open stored PDF " + storageKey,
                    exception
            );
        }
    }

    public void delete(String storageKey) {
        Path path = resolve(storageKey);
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new IngestException(
                    IngestErrorCode.STORAGE_WRITE_FAILED,
                    "Failed to remove stored PDF " + storageKey,
                    exception
            );
        }
    }

    Path resolve(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new IngestException(IngestErrorCode.STORAGE_PATH_INVALID, "storageKey must not be blank");
        }
        Path relative = Path.of(storageKey);
        if (relative.isAbsolute()) {
            throw new IngestException(IngestErrorCode.STORAGE_PATH_INVALID, "storageKey must be relative");
        }
        Path resolved = root.resolve(relative).normalize();
        if (!resolved.startsWith(root)) {
            throw new IngestException(IngestErrorCode.STORAGE_PATH_INVALID, "storageKey escapes storage root");
        }
        return resolved;
    }

    private void validateMetadata(String filename, String contentType, long declaredSize) {
        if (filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || !"application/pdf".equalsIgnoreCase(contentType)) {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "Only application/pdf files are accepted");
        }
        if (declaredSize <= 0) {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "PDF must not be empty");
        }
        if (declaredSize > maxPdfBytes) {
            throw new IngestException(IngestErrorCode.FILE_TOO_LARGE, "PDF exceeds the 50 MB limit");
        }
    }

    private long copyValidatedPdf(InputStream input, OutputStream output, MessageDigest digest) throws IOException {
        byte[] header = input.readNBytes(5);
        if (header.length != 5 || header[0] != '%' || header[1] != 'P' || header[2] != 'D'
                || header[3] != 'F' || header[4] != '-') {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "File does not have a PDF signature");
        }
        output.write(header);
        digest.update(header);
        long total = header.length;
        byte[] buffer = new byte[8192];
        for (int read; (read = input.read(buffer)) >= 0; ) {
            if (read == 0) {
                continue;
            }
            total += read;
            if (total > maxPdfBytes) {
                throw new IngestException(IngestErrorCode.FILE_TOO_LARGE, "PDF exceeds the 50 MB limit");
            }
            output.write(buffer, 0, read);
            digest.update(buffer, 0, read);
        }
        return total;
    }

    private void moveAtomically(Path temporary, Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void deleteTemporary(Path temporary, RuntimeException failure) {
        try {
            Files.deleteIfExists(temporary);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
