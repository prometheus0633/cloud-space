package com.example.cloud.storage;

import java.io.IOException;
import java.io.InputStream;

public interface StorageService {
    void save(String key, InputStream data) throws IOException;
    InputStream load(String key) throws IOException;
    void delete(String key) throws IOException;
}
