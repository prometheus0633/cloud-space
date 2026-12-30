package com.example.cloud.file;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.example.cloud.auth.User;
import com.example.cloud.auth.UserRepository;
import com.example.cloud.common.ApiException;
import com.example.cloud.storage.StorageService;

/**
 * The rules for files: ownership, quota and cleanup. The disk and the database can't share a transaction, so each
 * change is ordered to leave, at worst, an unused file on disk and never a listed file without its bytes.
 */
@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);
    private static final int MAX_TEXT = 255;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final FileRepository files;
    private final UserRepository users;
    private final StorageService storage;
    private final TransactionTemplate transaction;

    public FileService(FileRepository files, UserRepository users, StorageService storage,
            TransactionTemplate transaction) {
        this.files = files;
        this.users = users;
        this.storage = storage;
        this.transaction = transaction;
    }

    public record Listing(Page<StoredFile> page, User owner) {
    }

    public Listing list(UUID ownerId, int page, int size) {
        return new Listing(files.findByOwnerId(ownerId, PageRequest.of(page, size, NEWEST_FIRST)),
                users.findById(ownerId).orElseThrow(FileService::notFound));
    }

    public StoredFile upload(UUID ownerId, MultipartFile upload) throws IOException {
        String name = cleanName(upload.getOriginalFilename());
        String type = upload.getContentType();
        if (type == null || type.length() > MAX_TEXT) {
            type = "application/octet-stream";
        }
        StoredFile file = new StoredFile(ownerId, name, UUID.randomUUID().toString(), type, upload.getSize());
        try (InputStream data = upload.getInputStream()) {
            storage.save(file.getStorageKey(), data);
        }
        try {
            return transaction.execute(status -> {
                if (users.reserveSpace(ownerId, file.getSizeBytes()) == 0) {
                    throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "Not enough space left for this file.");
                }
                return files.save(file);
            });
        } catch (RuntimeException e) {
            deleteFromDisk(file.getStorageKey());
            throw e;
        }
    }

    public StoredFile find(UUID ownerId, UUID id) {
        return files.findByIdAndOwnerId(id, ownerId).orElseThrow(FileService::notFound);
    }

    public InputStream open(StoredFile file) throws IOException {
        return storage.load(file.getStorageKey());
    }

    public void delete(UUID ownerId, UUID id) {
        StoredFile file = find(ownerId, id);
        transaction.executeWithoutResult(status -> {
            if (files.deleteOwned(id, ownerId) == 0) {
                throw notFound();
            }
            users.releaseSpace(ownerId, file.getSizeBytes());
        });
        deleteFromDisk(file.getStorageKey());
    }

    private void deleteFromDisk(String key) {
        try {
            storage.delete(key);
        } catch (IOException e) {
            log.error("Unused file {} is still on disk, remove it by hand", key, e);
        }
    }

    /** Keeps the last part of a path some browsers send, without control characters. */
    private static String cleanName(String original) {
        String name = original == null ? "" : original;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        name = name.replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty() || name.length() > MAX_TEXT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The file name must have 1 to 255 characters.");
        }
        return name;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "File not found.");
    }
}
