package com.example.bangnc.repository;

import com.example.bangnc.model.DeletedFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface DeletedFileRepository extends JpaRepository<DeletedFile, UUID> {

    List<DeletedFile> findByDeletedTimeBefore(Instant limitDate);
}
