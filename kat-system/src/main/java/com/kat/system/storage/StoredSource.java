package com.kat.system.storage;

public record StoredSource(String storageKey, String sha256, long byteSize) {
}
