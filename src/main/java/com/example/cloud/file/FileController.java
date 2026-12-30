package com.example.cloud.file;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.cloud.auth.AccountPrincipal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService files;

    public FileController(FileService files) {
        this.files = files;
    }

    record FileView(UUID id, String name, long size, Instant createdAt) {

        static FileView of(StoredFile file) {
            return new FileView(file.getId(), file.getOriginalName(), file.getSizeBytes(), file.getCreatedAt());
        }
    }

    record FileList(List<FileView> files, int page, int totalPages, long totalFiles, String email, long usedBytes,
            long quotaBytes) {
    }

    @GetMapping
    FileList list(@AuthenticationPrincipal AccountPrincipal user,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        FileService.Listing listing = files.list(user.getId(), page, size);
        return new FileList(listing.page().map(FileView::of).getContent(), page, listing.page().getTotalPages(),
                listing.page().getTotalElements(), listing.owner().getEmail(), listing.owner().getUsedBytes(),
                listing.owner().getQuotaBytes());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    FileView upload(@AuthenticationPrincipal AccountPrincipal user, @RequestParam MultipartFile file)
            throws IOException {
        return FileView.of(files.upload(user.getId(), file));
    }

    @GetMapping("/{id}/content")
    ResponseEntity<InputStreamResource> download(@AuthenticationPrincipal AccountPrincipal user,
            @PathVariable UUID id) throws IOException {
        StoredFile file = files.find(user.getId(), id);
        return ResponseEntity.ok()
                .contentType(mediaType(file.getContentType()))
                .contentLength(file.getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.getOriginalName(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(files.open(file)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable UUID id) {
        files.delete(user.getId(), id);
    }

    private static MediaType mediaType(String type) {
        try {
            return MediaType.parseMediaType(type);
        } catch (InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
