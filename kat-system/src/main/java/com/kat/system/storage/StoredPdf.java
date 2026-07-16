package com.kat.system.storage;

public record StoredPdf(String storageKey, String sha256, long byteSize) {
    public StoredPdf(StoredSource source) {
        this(source.storageKey(), source.sha256(), source.byteSize());
    }
}
