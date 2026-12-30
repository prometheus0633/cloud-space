package com.example.cloud.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    /** Takes the space only if it fits in the quota. Returns 0 when it does not. */
    @Modifying
    @Query("""
            update User u set u.usedBytes = u.usedBytes + :size
            where u.id = :id and u.usedBytes + :size <= u.quotaBytes""")
    int reserveSpace(UUID id, long size);

    @Modifying
    @Query("update User u set u.usedBytes = u.usedBytes - :size where u.id = :id")
    int releaseSpace(UUID id, long size);
}
