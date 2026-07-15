package com.kat.system.document.chunk;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

public final class ContentChunkIds {

    // UUIDv5 namespace owned by the chunk identity scheme. The name is "<documentVersionId>:<ordinal>".
    private static final UUID NAMESPACE = UUID.fromString("9146e706-4c3d-5ef7-8e82-baa1ec19b2b7");

    private ContentChunkIds() {
    }

    public static UUID forVersionOrdinal(UUID documentVersionId, int ordinal) {
        if (documentVersionId == null) {
            throw new IllegalArgumentException("documentVersionId must not be null");
        }
        if (ordinal < 0) {
            throw new IllegalArgumentException("ordinal must not be negative");
        }
        byte[] name = (documentVersionId + ":" + ordinal).getBytes(StandardCharsets.UTF_8);
        return uuidV5(NAMESPACE, name);
    }

    private static UUID uuidV5(UUID namespace, byte[] name) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            sha1.update(ByteBuffer.allocate(16)
                    .putLong(namespace.getMostSignificantBits())
                    .putLong(namespace.getLeastSignificantBits())
                    .array());
            byte[] hash = sha1.digest(name);
            hash[6] = (byte) ((hash[6] & 0x0f) | 0x50);
            hash[8] = (byte) ((hash[8] & 0x3f) | 0x80);
            ByteBuffer bytes = ByteBuffer.wrap(hash);
            return new UUID(bytes.getLong(), bytes.getLong());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 is required by the Java runtime", exception);
        }
    }
}
