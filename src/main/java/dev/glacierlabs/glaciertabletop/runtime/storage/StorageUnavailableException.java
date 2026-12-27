package dev.glacierlabs.glaciertabletop.runtime.storage;

public final class StorageUnavailableException extends IllegalStateException {
    public StorageUnavailableException(String reason) {
        super("Storage is unavailable: " + reason);
    }
}
