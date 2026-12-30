package com.example.cloud.file;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Every query names the owner, so a file can't be reached by its id alone. */
public interface FileRepository extends JpaRepository<StoredFile, UUID> {

    Page<StoredFile> findByOwnerId(UUID ownerId, Pageable page);

    Optional<StoredFile> findByIdAndOwnerId(UUID id, UUID ownerId);

    /** Returns 0 if another request deleted the file first. */
    @Modifying
    @Query("delete from StoredFile f where f.id = :id and f.ownerId = :ownerId")
    int deleteOwned(UUID id, UUID ownerId);
}
