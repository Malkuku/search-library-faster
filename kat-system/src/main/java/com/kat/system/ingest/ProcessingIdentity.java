package com.kat.system.ingest;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

public final class ProcessingIdentity {

    public static final String PROCESSING_CONFIG = "{\"maxChunkChars\":800,\"normalizer\":\"nfc-lf-horizontal-v1\","
            + "\"overlapChars\":100,\"parsers\":{\"docx\":\"poi-ooxml-5.4.1\",\"html\":\"jsoup-1.21.1\","
            + "\"markdown\":\"flexmark-0.64.8\",\"pdf\":\"pdfbox-3.0.7\"},"
            + "\"splitter\":\"langchain4j-recursive\"}";
    public static final String PROCESSING_CONFIG_HASH = sha256(PROCESSING_CONFIG.getBytes(StandardCharsets.UTF_8));

    private ProcessingIdentity() {
    }

    public static String versionFingerprint(UUID documentId, String sourceContentHash) {
        MessageDigest digest = sha256Digest();
        updateLengthPrefixed(digest, documentId.toString());
        updateLengthPrefixed(digest, sourceContentHash);
        updateLengthPrefixed(digest, PROCESSING_CONFIG_HASH);
        return HexFormat.of().formatHex(digest.digest());
    }

    public static String sha256(byte[] content) {
        return HexFormat.of().formatHex(sha256Digest().digest(content));
    }

    private static void updateLengthPrefixed(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }

    private static MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }
}
