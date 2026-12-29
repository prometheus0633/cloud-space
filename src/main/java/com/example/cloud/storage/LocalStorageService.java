package com.example.cloud.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class LocalStorageService implements StorageService {

    private final Path root;

    public LocalStorageService(@Value("${storage.dir}") Path root) throws IOException {
        this.root = Files.createDirectories(root);
    }

    @Override
    public void save(String key, InputStream data) throws IOException {
        Path temp = Files.createTempFile(root, "upload-", ".tmp");
        try {
            Files.copy(data, temp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp, resolve(key), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public InputStream load(String key) throws IOException {
        return Files.newInputStream(resolve(key));
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(resolve(key));
    }

    /** Keys are server-generated UUIDs; anything else is rejected. */
    private Path resolve(String key) {
        return root.resolve(UUID.fromString(key).toString());
    }
}
