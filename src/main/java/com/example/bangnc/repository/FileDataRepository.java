package com.example.bangnc.repository;

import com.example.bangnc.model.FileData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FileDataRepository extends JpaRepository<FileData, UUID> {

    FileData findByNswCode(String nswCode);
    List<FileData> findByIdInAndFileExtension(List<UUID> ids, String fileExtension);
    FileData findByIdAndFileExtension(UUID id, String fileExtension);
}
