package com.kat.system.storage;

public record StoredPdf(String storageKey, String sha256, long byteSize) {
}
